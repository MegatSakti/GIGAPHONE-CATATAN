const {
  authenticateUser,
  errorResponse,
  hashDeviceToken,
  randomBytes,
  randomUUID,
  sendJson,
  supabaseRest
} = require("../../server/bridge");

module.exports = async function handler(req, res) {
  if (req.method !== "POST") {
    res.setHeader("Allow", "POST");
    return sendJson(res, 405, { error: "Metode tidak diizinkan." });
  }

  try {
    const user = await authenticateUser(req);
    if (!user) return sendJson(res, 401, { error: "Sesi login tidak valid." });

    const token = `gp_${randomBytes(32).toString("hex")}`;
    const deviceId = randomUUID();
    const rows = await supabaseRest("bridge_devices", {
      method: "POST",
      body: {
        id: deviceId,
        user_id: user.id,
        token_hash: hashDeviceToken(token)
      },
      prefer: "return=representation"
    });
    const device = rows?.[0];
    if (!device) throw new Error("Token perangkat tidak berhasil dibuat.");
    return sendJson(res, 201, {
      deviceId: device.id,
      createdAt: device.created_at,
      token
    });
  } catch (error) {
    return errorResponse(res, error);
  }
};
