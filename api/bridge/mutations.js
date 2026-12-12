const {
  UUID_PATTERN,
  authenticateDevice,
  errorResponse,
  readJsonBody,
  sendJson,
  supabaseRest
} = require("../../server/bridge");

function isValidAmount(value) {
  return Number.isSafeInteger(value) && value > 0;
}

module.exports = async function handler(req, res) {
  if (req.method !== "POST") {
    res.setHeader("Allow", "POST");
    return sendJson(res, 405, { error: "Metode tidak diizinkan." });
  }

  try {
    const device = await authenticateDevice(req);
    if (!device) return sendJson(res, 401, { error: "Token perangkat tidak valid atau sudah dicabut." });

    const body = readJsonBody(req);
    if (typeof body.mutationId !== "string" ||
        typeof body.idempotencyKey !== "string" ||
        typeof body.amount !== "number" ||
        typeof body.direction !== "string" ||
        typeof body.accountId !== "string" ||
        typeof body.transactionAt !== "string" ||
        typeof body.description !== "string" ||
        typeof body.needsReview !== "boolean") {
      return sendJson(res, 400, { error: "Format data mutasi tidak valid." });
    }

    const mutationId = body.mutationId;
    const idempotencyKey = body.idempotencyKey;
    const amount = body.amount;
    const direction = body.direction;
    const transactionAt = new Date(body.transactionAt);
    const accountId = body.accountId;
    const description = body.description
      .replace(/[\u0000-\u001f\u007f]/g, " ")
      .trim()
      .slice(0, 160);
    const needsReview = body.needsReview === true;

    if (!UUID_PATTERN.test(mutationId) || !/^[0-9a-f]{64}$/i.test(idempotencyKey)) {
      return sendJson(res, 400, { error: "ID mutasi atau idempotency key tidak valid." });
    }
    if (!isValidAmount(amount) || !["incoming", "outgoing"].includes(direction) ||
        accountId !== "seabank" || !Number.isFinite(transactionAt.getTime()) ||
        body.status !== "pending_input") {
      return sendJson(res, 400, { error: "Data mutasi tidak valid." });
    }

    await supabaseRest(`bridge_devices?id=eq.${device.id}`, {
      method: "PATCH",
      body: { last_used_at: new Date().toISOString() },
      prefer: "return=minimal"
    });

    const stateRows = await supabaseRest(
      `app_state?user_id=eq.${device.user_id}&select=state&limit=1`
    );
    const processedIds = stateRows?.[0]?.state?.processedBridgeMutationIds;
    const alreadyProcessed = Array.isArray(processedIds) && processedIds.includes(mutationId);

    const mutation = {
      id: mutationId,
      user_id: device.user_id,
      device_id: device.id,
      account_id: accountId,
      amount,
      direction,
      transaction_at: transactionAt.toISOString(),
      description,
      needs_review: needsReview,
      idempotency_key: idempotencyKey,
      status: alreadyProcessed ? "processed" : "pending_input",
      processed_at: alreadyProcessed ? new Date().toISOString() : null
    };

    let rows;
    let inserted = true;
    try {
      rows = await supabaseRest("bridge_mutations?on_conflict=user_id,idempotency_key", {
        method: "POST",
        body: mutation,
        prefer: "resolution=ignore-duplicates,return=representation"
      });
    } catch (error) {
      if (error.code !== "23505") throw error;
      inserted = false;
      rows = await supabaseRest(
        `bridge_mutations?id=eq.${mutationId}&user_id=eq.${device.user_id}&select=id,status&limit=1`
      );
    }

    let saved = rows?.[0];
    if (!saved) {
      inserted = false;
      const existing = await supabaseRest(
        `bridge_mutations?user_id=eq.${device.user_id}&idempotency_key=eq.${idempotencyKey}&select=id,status&limit=1`
      );
      saved = existing?.[0];
    }
    if (!saved) throw new Error("Mutasi tidak dapat dipastikan tersimpan.");

    if (alreadyProcessed && saved.status !== "processed") {
      const updated = await supabaseRest(
        `bridge_mutations?id=eq.${saved.id}&user_id=eq.${device.user_id}`,
        {
          method: "PATCH",
          body: { status: "processed", processed_at: new Date().toISOString() },
          prefer: "return=representation"
        }
      );
      saved = updated?.[0] || { ...saved, status: "processed" };
    }

    return sendJson(res, inserted ? 201 : 200, {
      mutationId: saved.id,
      status: saved.status
    });
  } catch (error) {
    return errorResponse(res, error);
  }
};
