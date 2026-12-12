const { createHash, randomBytes, randomUUID } = require("node:crypto");

const UUID_PATTERN = /^[0-9a-f]{8}-[0-9a-f]{4}-[1-8][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i;

function getConfig() {
  const url = process.env.SUPABASE_URL;
  const apiKey = process.env.SUPABASE_PUBLISHABLE_KEY || process.env.SUPABASE_ANON_KEY;
  const serviceRoleKey = process.env.SUPABASE_SERVICE_ROLE_KEY;
  if (!url || !apiKey || !serviceRoleKey) {
    throw new Error("Konfigurasi Supabase server belum lengkap.");
  }
  return { url: url.replace(/\/+$/, ""), apiKey, serviceRoleKey };
}

function sendJson(res, status, body) {
  res.statusCode = status;
  res.setHeader("Content-Type", "application/json; charset=utf-8");
  res.setHeader("Cache-Control", "no-store");
  res.end(JSON.stringify(body));
}

function getBearerToken(req) {
  const header = req.headers.authorization || "";
  const match = /^Bearer\s+(.+)$/i.exec(header);
  return match?.[1] || "";
}

function readJsonBody(req) {
  if (req.body && typeof req.body === "object") {
    if (JSON.stringify(req.body).length > 12_000) {
      const error = new Error("Ukuran data terlalu besar.");
      error.status = 400;
      throw error;
    }
    return req.body;
  }
  const text = typeof req.body === "string" ? req.body : "";
  if (text.length > 12_000) {
    const error = new Error("Ukuran data terlalu besar.");
    error.status = 400;
    throw error;
  }
  if (!text) return {};
  try {
    return JSON.parse(text);
  } catch {
    const error = new Error("Format JSON tidak valid.");
    error.status = 400;
    throw error;
  }
}

async function supabaseRest(path, { method = "GET", body, prefer } = {}) {
  const { url, serviceRoleKey } = getConfig();
  const response = await fetch(`${url}/rest/v1/${path}`, {
    method,
    headers: {
      apikey: serviceRoleKey,
      Authorization: `Bearer ${serviceRoleKey}`,
      ...(body === undefined ? {} : { "Content-Type": "application/json" }),
      ...(prefer ? { Prefer: prefer } : {})
    },
    ...(body === undefined ? {} : { body: JSON.stringify(body) })
  });
  const responseText = await response.text();
  let data = null;
  if (responseText) {
    try {
      data = JSON.parse(responseText);
    } catch {
      data = null;
    }
  }
  if (!response.ok) {
    const error = new Error(data?.message || `Supabase mengembalikan HTTP ${response.status}.`);
    error.status = response.status;
    error.code = data?.code;
    throw error;
  }
  return data;
}

async function authenticateUser(req) {
  const accessToken = getBearerToken(req);
  if (!accessToken) return null;
  const { url, apiKey } = getConfig();
  const response = await fetch(`${url}/auth/v1/user`, {
    headers: {
      apikey: apiKey,
      Authorization: `Bearer ${accessToken}`
    }
  });
  if (!response.ok) return null;
  const user = await response.json();
  return UUID_PATTERN.test(user.id || "") ? user : null;
}

function hashDeviceToken(token) {
  return createHash("sha256").update(token).digest("hex");
}

async function authenticateDevice(req) {
  const token = getBearerToken(req);
  if (!/^gp_[0-9a-f]{64}$/i.test(token)) return null;
  const tokenHash = hashDeviceToken(token);
  const rows = await supabaseRest(
    `bridge_devices?token_hash=eq.${tokenHash}&select=id,user_id,revoked_at&limit=1`
  );
  const device = rows?.[0];
  if (!device || device.revoked_at) return null;
  return device;
}

function errorResponse(res, error) {
  const status = error.status >= 400 && error.status < 600 ? error.status : 500;
  sendJson(res, status, { error: status === 500 ? "Bridge API gagal memproses permintaan." : error.message });
}

module.exports = {
  UUID_PATTERN,
  authenticateDevice,
  authenticateUser,
  errorResponse,
  getBearerToken,
  getConfig,
  hashDeviceToken,
  randomBytes,
  randomUUID,
  readJsonBody,
  sendJson,
  supabaseRest
};
