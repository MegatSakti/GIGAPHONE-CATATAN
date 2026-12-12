const {
  UUID_PATTERN,
  authenticateUser,
  errorResponse,
  sendJson,
  supabaseRest
} = require("../../server/bridge");

module.exports = async function handler(req, res) {
  if (!["GET", "DELETE"].includes(req.method)) {
    res.setHeader("Allow", "GET, DELETE");
    return sendJson(res, 405, { error: "Metode tidak diizinkan." });
  }

  try {
    const user = await authenticateUser(req);
    if (!user) return sendJson(res, 401, { error: "Sesi login tidak valid." });

    if (req.method === "GET") {
      const devices = await supabaseRest(
        `bridge_devices?user_id=eq.${user.id}&revoked_at=is.null&select=id,created_at,last_used_at&order=created_at.desc`
      );
      return sendJson(res, 200, { devices: devices || [] });
    }

    const deviceId = String(req.query?.id || "");
    if (!UUID_PATTERN.test(deviceId)) return sendJson(res, 400, { error: "ID perangkat tidak valid." });
    await supabaseRest(
      `bridge_devices?id=eq.${deviceId}&user_id=eq.${user.id}&revoked_at=is.null`,
      {
        method: "PATCH",
        body: { revoked_at: new Date().toISOString() },
        prefer: "return=minimal"
      }
    );
    return sendJson(res, 200, { revoked: true });
  } catch (error) {
    return errorResponse(res, error);
  }
};
