const CHALLENGE_TTL_SECONDS = 60;
const SESSION_TTL_SECONDS = 24 * 60 * 60;
const RECORD_TTL_SECONDS = 14 * 24 * 60 * 60;
const CATACOMBS_CACHE_TTL_MS = 5 * 60 * 1000;
const KUUDRA_CACHE_TTL_MS = 10 * 60 * 1000;
const CATACOMBS_NEGATIVE_CACHE_TTL_MS = 60 * 1000;
const UUID_CACHE_TTL_MS = 30 * 60 * 1000;
const ELECTION_CACHE_TTL_MS = 10 * 60 * 1000;
const MAX_NBT_GZIP_DECOMPRESSED_BYTES = 2 * 1024 * 1024;
const PUBLIC_KEYS_CACHE_TTL_MS = 24 * 60 * 60 * 1000;
const MAX_BATCH_UUIDS = 64;
const MAX_DIRECTORY_PLAYERS = 250;
const MAX_BODY_BYTES = 16384;

const MOJANG_PUBLIC_KEYS_URL = "https://api.minecraftservices.com/publickeys";
const MOJANG_FALLBACK_CERT_KEYS_B64 = [
  "MIICIjANBgkqhkiG9w0BAQEFAAOCAg8AMIICCgKCAgEAylB4B6m5lz7jwrcFz6Fd/fnfUhcvlxsTSn5kIK/2aGG1C3kMy4VjhwlxF6BFUSnfxhNswPjh3ZitkBxEAFY25uzkJFRwHwVA9mdwjashXILtR6OqdLXXFVyUPIURLOSWqGNBtb08EN5fMnG8iFLgEJIBMxs9BvF3s3/FhuHyPKiVTZmXY0WY4ZyYqvoKR+XjaTRPPvBsDa4WI2u1zxXMeHlodT3lnCzVvyOYBLXL6CJgByuOxccJ8hnXfF9yY4F0aeL080Jz/3+EBNG8RO4ByhtBf4Ny8NQ6stWsjfeUIvH7bU/4zCYcYOq4WrInXHqS8qruDmIl7P5XXGcabuzQstPf/h2CRAUpP/PlHXcMlvewjmGU6MfDK+lifScNYwjPxRo4nKTGFZf/0aqHCh/EAsQyLKrOIYRE0lDG3bzBh8ogIMLAugsAfBb6M3mqCqKaTMAf/VAjh5FFJnjS+7bE+bZEV0qwax1CEoPPJL1fIQjOS8zj086gjpGRCtSy9+bTPTfTR/SJ+VUB5G2IeCItkNHpJX2ygojFZ9n5Fnj7R9ZnOM+L8nyIjPu3aePvtcrXlyLhH/hvOfIOjPxOlqW+O5QwSFP4OEcyLAUgDdUgyW36Z5mB285uKW/ighzZsOTevVUG2QwDItObIV6i8RCxFbN2oDHyPaO5j1tTaBNyVt8CAwEAAQ==",
  "MIICIjANBgkqhkiG9w0BAQEFAAOCAg8AMIICCgKCAgEAt4t9NPuu7cktclnaH7eZj0omkLcJHeLz5MKsyJEntHZ0INtuBjSSul3Pp3pBeJN8k3ADdcdBLUN90bcAi7WsQqTx3Ft363q3W7TbM8j2iTEdp/0uVspoRt/DP1tkaWFs/w2WwUv9jbVoBUzfUc4pSTIxRwdjmqjZQfvjwKNDbOx3IhP2H0WXodbISejPi1wBZqNW4m1rnZAXp/EpUguxA8mobCa4vUCBkyFDyXdl69/wUSJHyCPmgcMJ364OlAhIqtwVPShBZObvrK/f0BYk6ShJD3N7TFDatSYsIIdcTKRknaIm91s+EsMrdB9U4Yw+ZJ/pyCB4S3vk8zfDCnb0DWIxYH3/EMzaxl77djmTmMzi/JDITup5z3jfWtRZmrAhU2/+W5IO5hEpo3/bCS9PXIY5xb41Lmp2ZO8dXKtyD66Chchy0W129n8vPl2GIruOdrxsjZAHnneyAb9jm0uaGaphwnEnuecX/qgHY6ZMtayvLLsPst8PO6R1vufMy8WqjK+j7LnC1krL7CPDg0NEhyQTmw5l+NCNjSlvB1juM9V4PARg0bYCOkGXm7ydRCjSSH8CJXZpwnd5cBB5WKAX3KPzutRgMi/LFwNSMZzFuUyXaYOZPpD259yqph1LmGqegEdDriACVU+dVEONFMm8eIuBofe7ljmsAFKW9BINwK0CAwEAAQ==",
];

let cachedCertKeys = null;
let cachedCertKeysFetchedAt = 0;

const RATE_WINDOW_MS = 60_000;
const RATE_LIMIT_MAX_BUCKETS = 4096;
const RATE_LIMITS = {
  challenge: 15,
  authSession: 15,
  sync: 30,
  query: 60,
  directory: 30,
  catacombs: 20,
  catacombsUser: 20,
  kuudra: 30,
  kuudraUser: 20,
  kuudraBatch: 30,
  kuudraBatchUser: 25,
};

const UUID_RE = /^[0-9a-f]{32}$/;
const NAME_RE = /^[A-Za-z0-9_]{1,16}$/;
const HEX_COLOR_RE = /^#[0-9A-Fa-f]{6}$/;
const ANIM_COLOR_RE = /^(GRADIENT|WAVE|BREATHE|BLINK|SHIMMER|PULSE|NEON|SPARKLE|SCANNER):#[0-9A-Fa-f]{6}:#[0-9A-Fa-f]{6}$/i;
const REMOTE_COSMETIC_ID_RE = /^[a-z0-9][a-z0-9_-]{0,47}$/;

const rateBuckets = new Map();

export default {
  async fetch(request, env) {
    if (request.method === "OPTIONS") {
      return corsJson(204, null);
    }

    const url = new URL(request.url);
    const path = url.pathname.replace(/\/+$/, "");

    try {
      if (request.method === "GET" && path === "/health") {
        return corsJson(200, { ok: true, service: "wish-cosmetics-worker", storage: "d1" });
      }

      if (!env || !env.COSMETICS_DB) {
        return corsJson(503, { ok: false, error: "Database binding COSMETICS_DB not configured" });
      }

      if (request.method === "POST" && path === "/v1/cosmetics/challenge") {
        const limited = enforceRateLimit(request, "challenge");
        if (limited) return limited;
        return await handleChallenge(request, env);
      }
      if (request.method === "POST" && path === "/v1/auth/session") {
        const limited = enforceRateLimit(request, "authSession");
        if (limited) return limited;
        return await handleAuthSession(request, env);
      }
      if (request.method === "POST" && path === "/v1/cosmetics/sync") {
        const limited = enforceRateLimit(request, "sync");
        if (limited) return limited;
        return await handleSync(request, env);
      }
      if (request.method === "POST" && path === "/v1/cosmetics/query") {
        const limited = enforceRateLimit(request, "query");
        if (limited) return limited;
        return await handleQuery(request, env);
      }
      if (request.method === "GET" && path === "/v1/cosmetics/directory") {
        const limited = enforceRateLimit(request, "directory");
        if (limited) return limited;
        return await handleDirectory(env);
      }
      if (request.method === "GET" && path === "/v1/hypixel/catacombs") {
        const limited = enforceRateLimit(request, "catacombs");
        if (limited) return limited;
        return await handleHypixelCatacombs(request, url, env);
      }
      if (request.method === "GET" && path === "/v1/hypixel/kuudra") {
        const limited = enforceRateLimit(request, "kuudra");
        if (limited) return limited;
        return await handleHypixelKuudra(request, url, env);
      }
      if (request.method === "GET" && path === "/v1/hypixel/kuudra/batch") {
        const limited = enforceRateLimit(request, "kuudraBatch");
        if (limited) return limited;
        return await handleHypixelKuudraBatch(request, url, env);
      }
      return corsJson(404, { ok: false, error: "Not found" });
    } catch (_err) {
      return corsJson(500, { ok: false, error: "Internal error" });
    }
  },

  async scheduled(_event, env) {
    if (!env || !env.COSMETICS_DB) return;
    const now = Date.now();
    await env.COSMETICS_DB
      .prepare("DELETE FROM challenges WHERE expires_at <= ?")
      .bind(now)
      .run();
    await env.COSMETICS_DB
      .prepare("DELETE FROM players WHERE expires_at <= ?")
      .bind(now)
      .run();
    try {
      await env.COSMETICS_DB
        .prepare("DELETE FROM hypixel_catacombs_cache WHERE expires_at <= ?")
        .bind(now)
        .run();
    } catch {
    }
  },
};

function enforceRateLimit(request, routeKey, customSubject = null) {
  const maxReqs = RATE_LIMITS[routeKey];
  if (!maxReqs) return null;

  const subject = customSubject || request.headers.get("CF-Connecting-IP") || "unknown";
  const bucketKey = `${routeKey}:${subject}`;
  const now = Date.now();

  let entry = rateBuckets.get(bucketKey);
  if (!entry || now >= entry.resetAt) {
    if (rateBuckets.size >= RATE_LIMIT_MAX_BUCKETS) {
      pruneRateBuckets(now);
    }
    entry = { count: 1, resetAt: now + RATE_WINDOW_MS };
    rateBuckets.set(bucketKey, entry);
    return null;
  }

  entry.count += 1;
  if (entry.count > maxReqs) {
    const retryAfterSec = Math.max(1, Math.ceil((entry.resetAt - now) / 1000));
    return corsJson(
      429,
      { ok: false, error: "Too many requests", retryAfterSec },
      { "Retry-After": String(retryAfterSec) }
    );
  }
  return null;
}

function pruneRateBuckets(now) {
  for (const [k, v] of rateBuckets.entries()) {
    if (now >= v.resetAt) {
      rateBuckets.delete(k);
    }
  }
  while (rateBuckets.size >= RATE_LIMIT_MAX_BUCKETS) {
    const oldestKey = rateBuckets.keys().next().value;
    if (oldestKey === undefined) break;
    rateBuckets.delete(oldestKey);
  }
}

async function handleChallenge(request, env) {
  const body = await readJsonSafe(request);
  if (!body) return corsJson(400, { ok: false, error: "Invalid JSON" });

  const uuid = normalizeCompactUuid(body.uuid);
  const clientNonce = typeof body.clientNonce === "string" ? body.clientNonce.trim() : "";
  if (!uuid || clientNonce.length < 8 || clientNonce.length > 64) {
    return corsJson(400, { ok: false, error: "Invalid challenge parameters" });
  }

  const randomBytes = crypto.getRandomValues(new Uint8Array(16));
  const serverNonce = toHex(randomBytes);
  const digestInput = new TextEncoder().encode(`wish-cosmetic:${uuid}:${serverNonce}:${clientNonce}`);
  const sha1Buf = await crypto.subtle.digest("SHA-1", digestInput);
  const serverId = mojangSignedHex(new Uint8Array(sha1Buf));

  const expiresAt = Date.now() + CHALLENGE_TTL_SECONDS * 1000;
  await env.COSMETICS_DB
    .prepare(
      `INSERT INTO challenges (uuid, server_id, expires_at)
       VALUES (?, ?, ?)
       ON CONFLICT(uuid) DO UPDATE SET
         server_id = excluded.server_id,
         expires_at = excluded.expires_at`
    )
    .bind(uuid, serverId, expiresAt)
    .run();

  return corsJson(200, { ok: true, serverId, expiresInSec: CHALLENGE_TTL_SECONDS });
}

async function authenticateRequestBody(request, body, env) {
  const uuid = normalizeCompactUuid(body.uuid);
  const username = typeof body.username === "string" ? body.username.trim() : "";
  if (!uuid || !NAME_RE.test(username)) {
    return { ok: false, response: corsJson(400, { ok: false, error: "Invalid uuid or username" }) };
  }

  let verifiedBy = "";
  let issuedToken = null;

  const authHeader = request.headers.get("Authorization") || "";
  if (authHeader.startsWith("Bearer ") && env.HMAC_SECRET) {
    const token = authHeader.slice(7).trim();
    const tokenUuid = await verifyHmacToken(token, env.HMAC_SECRET);
    if (tokenUuid === uuid) {
      verifiedBy = "token";
    }
  }

  if (!verifiedBy) {
    const serverId = typeof body.serverId === "string" ? body.serverId.trim() : "";
    if (!serverId || serverId.length > 64) {
      return { ok: false, response: corsJson(401, { ok: false, error: "Missing serverId or valid token" }) };
    }

    const now = Date.now();
    const consumed = await env.COSMETICS_DB
      .prepare("DELETE FROM challenges WHERE uuid = ? AND server_id = ? AND expires_at > ?")
      .bind(uuid, serverId, now)
      .run();

    if (!consumed || !consumed.meta || consumed.meta.changes !== 1) {
      return { ok: false, response: corsJson(401, { ok: false, error: "Challenge expired or invalid" }) };
    }

    if (body.cert && typeof body.challengeSignature === "string") {
      const certCheck = await verifyMojangCertificateAndChallenge(uuid, serverId, body.cert, body.challengeSignature);
      if (!certCheck.ok) {
        return { ok: false, response: corsJson(403, { ok: false, error: certCheck.error }) };
      }
      verifiedBy = "mojang-cert";
    } else {
      const mojangCheck = await verifyMojangHasJoined(uuid, username, serverId);
      if (!mojangCheck.ok) {
        return {
          ok: false,
          response: corsJson(403, {
            ok: false,
            error: `Mojang session verification failed (Mojang HTTP ${mojangCheck.status})`,
          }),
        };
      }
      verifiedBy = "mojang";
    }
    if (env.HMAC_SECRET) {
      issuedToken = await signHmacToken(uuid, env.HMAC_SECRET, SESSION_TTL_SECONDS);
    }
  }

  return { ok: true, uuid, username, verifiedBy, issuedToken };
}

async function handleAuthSession(request, env) {
  const body = await readJsonSafe(request);
  if (!body) return corsJson(400, { ok: false, error: "Invalid JSON" });

  const auth = await authenticateRequestBody(request, body, env);
  if (!auth.ok) return auth.response;

  const resp = { ok: true, verifiedBy: auth.verifiedBy };
  if (auth.issuedToken) {
    resp.token = auth.issuedToken;
    resp.expiresInSec = SESSION_TTL_SECONDS;
  }
  return corsJson(200, resp);
}

async function handleSync(request, env) {
  const body = await readJsonSafe(request);
  if (!body) return corsJson(400, { ok: false, error: "Invalid JSON" });

  const auth = await authenticateRequestBody(request, body, env);
  if (!auth.ok) return auth.response;

  const now = Date.now();
  const record = buildSanitizedPlayerRecord(auth.uuid, auth.username, body, now);
  const expiresAt = now + RECORD_TTL_SECONDS * 1000;

  await env.COSMETICS_DB
    .prepare(
      `INSERT INTO players (uuid, payload, updated_at, expires_at)
       VALUES (?, ?, ?, ?)
       ON CONFLICT(uuid) DO UPDATE SET
         payload = excluded.payload,
         updated_at = excluded.updated_at,
         expires_at = excluded.expires_at`
    )
    .bind(auth.uuid, JSON.stringify(record), now, expiresAt)
    .run();

  const resp = { ok: true, verifiedBy: auth.verifiedBy, player: record };
  if (auth.issuedToken) {
    resp.token = auth.issuedToken;
    resp.expiresInSec = SESSION_TTL_SECONDS;
  }
  return corsJson(200, resp);
}

async function handleHypixelCatacombs(request, url, env) {
  if (!env.HMAC_SECRET) {
    return corsJson(503, { ok: false, error: "Worker auth secret not configured" });
  }

  const authHeader = request.headers.get("Authorization") || "";
  if (!authHeader.startsWith("Bearer ")) {
    return corsJson(401, { ok: false, error: "Valid Wish session token required" });
  }
  const callerUuid = await verifyHmacToken(authHeader.slice(7).trim(), env.HMAC_SECRET);
  if (!callerUuid) {
    return corsJson(401, { ok: false, error: "Session token invalid or expired" });
  }

  const userLimited = enforceRateLimit(request, "catacombsUser", callerUuid);
  if (userLimited) return userLimited;

  const hypixelKey = typeof env.HYPIXEL_API_KEY === "string" ? env.HYPIXEL_API_KEY.trim() : "";
  if (!hypixelKey) {
    return corsJson(503, { ok: false, error: "Hypixel API key not configured on worker" });
  }

  const rawUuid = url.searchParams.get("uuid");
  const rawName = url.searchParams.get("name");
  let targetUuid = rawUuid ? normalizeCompactUuid(rawUuid) : null;
  let targetUsername = typeof rawName === "string" ? rawName.trim() : "";

  if (rawUuid && !targetUuid) {
    return corsJson(400, { ok: false, error: "Invalid uuid parameter" });
  }
  if (!targetUuid && !NAME_RE.test(targetUsername)) {
    return corsJson(400, { ok: false, error: "Missing valid name or uuid parameter" });
  }

  if (!targetUuid) {
    const resolved = await resolveMinecraftUuidCached(targetUsername, env);
    if (!resolved.ok) {
      return corsJson(resolved.status, { ok: false, error: resolved.error });
    }
    targetUuid = resolved.uuid;
    targetUsername = resolved.username;
  }

  const cataCacheKey = `cata:v3:${targetUuid}`;
  const [cachedSummary, mayorXpBonusRatio] = await Promise.all([
    readCatacombsCache(env, cataCacheKey),
    getActiveMayorCatacombsBonus(env),
  ]);
  if (cachedSummary) {
    if (cachedSummary.notFound) {
      return corsJson(404, { ok: false, error: cachedSummary.error || "No SkyBlock dungeon data found" });
    }
    return corsJson(200, {
      ok: true,
      cached: true,
      data: { ...cachedSummary.data, mayorXpBonusRatio },
    });
  }

  let hypixelRes;
  try {
    hypixelRes = await fetch(`https://api.hypixel.net/v2/skyblock/profiles?uuid=${encodeURIComponent(targetUuid)}`, {
      method: "GET",
      headers: {
        "API-Key": hypixelKey,
        "User-Agent": "Wish-Cosmetics-Worker/1.1.8",
        Accept: "application/json",
      },
      signal: AbortSignal.timeout(6000),
    });
  } catch {
    return corsJson(502, { ok: false, error: "Failed to contact Hypixel API" });
  }

  if (hypixelRes.status === 429) {
    const retryAfter = hypixelRes.headers.get("Retry-After") || "10";
    return corsJson(429, { ok: false, error: "Hypixel API rate limit reached" }, { "Retry-After": retryAfter });
  }
  if (hypixelRes.status === 403) {
    return corsJson(503, { ok: false, error: "Worker Hypixel API key rejected" });
  }
  if (hypixelRes.status !== 200) {
    return corsJson(502, { ok: false, error: `Hypixel API returned HTTP ${hypixelRes.status}` });
  }

  const payload = await hypixelRes.json().catch(() => null);
  if (!payload || payload.success !== true) {
    return corsJson(502, { ok: false, error: "Invalid Hypixel API response" });
  }

  const summary = await extractHypixelCatacombsSummary(payload, targetUuid, targetUsername || targetUuid);
  if (!summary) {
    const err = `No SkyBlock Catacombs data found for ${targetUsername || targetUuid}`;
    await writeCatacombsCache(env, cataCacheKey, { notFound: true, error: err }, CATACOMBS_NEGATIVE_CACHE_TTL_MS);
    return corsJson(404, { ok: false, error: err });
  }

  await writeCatacombsCache(env, cataCacheKey, { notFound: false, data: summary }, CATACOMBS_CACHE_TTL_MS);
  return corsJson(200, {
    ok: true,
    cached: false,
    data: { ...summary, mayorXpBonusRatio },
  });
}

async function fetchOrCacheKuudra(targetUuidInput, targetUsernameInput, env, hypixelKey) {
  let targetUuid = targetUuidInput;
  let targetUsername = targetUsernameInput;

  if (!targetUuid) {
    const resolved = await resolveMinecraftUuidCached(targetUsername, env);
    if (!resolved.ok) {
      return { ok: false, status: resolved.status, error: resolved.error };
    }
    targetUuid = resolved.uuid;
    targetUsername = resolved.username;
  }

  const cacheKey = `kuudra:v4:${targetUuid}`;
  const cachedSummary = await readCatacombsCache(env, cacheKey);
  if (cachedSummary) {
    if (cachedSummary.notFound) {
      return { ok: false, status: 404, error: cachedSummary.error || "No SkyBlock Kuudra data found" };
    }
    return { ok: true, status: 200, cached: true, data: cachedSummary.data };
  }

  let hypixelRes;
  try {
    hypixelRes = await fetch(`https://api.hypixel.net/v2/skyblock/profiles?uuid=${encodeURIComponent(targetUuid)}`, {
      method: "GET",
      headers: {
        "API-Key": hypixelKey,
        "User-Agent": "Wish-Cosmetics-Worker/1.1.8",
        Accept: "application/json",
      },
      signal: AbortSignal.timeout(6000),
    });
  } catch {
    return { ok: false, status: 502, error: "Failed to contact Hypixel API" };
  }

  if (hypixelRes.status === 429) {
    const retryAfter = hypixelRes.headers.get("Retry-After") || "10";
    return { ok: false, status: 429, error: "Hypixel API rate limit reached", retryAfter };
  }
  if (hypixelRes.status === 403) {
    return { ok: false, status: 503, error: "Worker Hypixel API key rejected" };
  }
  if (hypixelRes.status !== 200) {
    return { ok: false, status: 502, error: `Hypixel API returned HTTP ${hypixelRes.status}` };
  }

  const payload = await hypixelRes.json().catch(() => null);
  if (!payload || payload.success !== true) {
    return { ok: false, status: 502, error: "Invalid Hypixel API response" };
  }

  const summary = await extractHypixelKuudraSummary(payload, targetUuid, targetUsername || targetUuid);
  if (!summary) {
    const err = `No SkyBlock Kuudra data found for ${targetUsername || targetUuid}`;
    await writeCatacombsCache(env, cacheKey, { notFound: true, error: err }, CATACOMBS_NEGATIVE_CACHE_TTL_MS);
    return { ok: false, status: 404, error: err };
  }

  await writeCatacombsCache(env, cacheKey, { notFound: false, data: summary }, KUUDRA_CACHE_TTL_MS);
  return { ok: true, status: 200, cached: false, data: summary };
}

async function handleHypixelKuudraBatch(request, url, env) {
  if (!env.HMAC_SECRET) {
    return corsJson(503, { ok: false, error: "Worker auth secret not configured" });
  }

  const authHeader = request.headers.get("Authorization") || "";
  if (!authHeader.startsWith("Bearer ")) {
    return corsJson(401, { ok: false, error: "Valid Wish session token required" });
  }
  const callerUuid = await verifyHmacToken(authHeader.slice(7).trim(), env.HMAC_SECRET);
  if (!callerUuid) {
    return corsJson(401, { ok: false, error: "Session token invalid or expired" });
  }

  const userLimited = enforceRateLimit(request, "kuudraBatchUser", callerUuid);
  if (userLimited) return userLimited;

  const hypixelKey = typeof env.HYPIXEL_API_KEY === "string" ? env.HYPIXEL_API_KEY.trim() : "";
  if (!hypixelKey) {
    return corsJson(503, { ok: false, error: "Hypixel API key not configured on worker" });
  }

  const rawNames = url.searchParams.get("names") || "";
  const seen = new Set();
  const names = [];
  for (const part of rawNames.split(",")) {
    const trimmed = part.trim();
    if (!NAME_RE.test(trimmed)) continue;
    const lower = trimmed.toLowerCase();
    if (seen.has(lower)) continue;
    seen.add(lower);
    names.push(trimmed);
    if (names.length >= 4) break;
  }
  if (names.length === 0) {
    return corsJson(400, { ok: false, error: "Missing valid names parameter" });
  }

  const outcomes = await Promise.all(
    names.map((name) => fetchOrCacheKuudra(null, name, env, hypixelKey))
  );

  const results = {};
  let rateLimited = false;
  let retryAfter = "0";
  for (let i = 0; i < outcomes.length; i++) {
    const outcome = outcomes[i];
    if (outcome.ok && outcome.data) {
      results[names[i].toLowerCase()] = outcome.data;
    } else if (outcome.status === 429) {
      rateLimited = true;
      retryAfter = outcome.retryAfter || "10";
    }
  }

  return corsJson(200, { ok: true, rateLimited, retryAfter, results });
}

async function handleHypixelKuudra(request, url, env) {
  if (!env.HMAC_SECRET) {
    return corsJson(503, { ok: false, error: "Worker auth secret not configured" });
  }

  const authHeader = request.headers.get("Authorization") || "";
  if (!authHeader.startsWith("Bearer ")) {
    return corsJson(401, { ok: false, error: "Valid Wish session token required" });
  }
  const callerUuid = await verifyHmacToken(authHeader.slice(7).trim(), env.HMAC_SECRET);
  if (!callerUuid) {
    return corsJson(401, { ok: false, error: "Session token invalid or expired" });
  }

  const userLimited = enforceRateLimit(request, "kuudraUser", callerUuid);
  if (userLimited) return userLimited;

  const hypixelKey = typeof env.HYPIXEL_API_KEY === "string" ? env.HYPIXEL_API_KEY.trim() : "";
  if (!hypixelKey) {
    return corsJson(503, { ok: false, error: "Hypixel API key not configured on worker" });
  }

  const rawUuid = url.searchParams.get("uuid");
  const rawName = url.searchParams.get("name");
  const targetUuid = rawUuid ? normalizeCompactUuid(rawUuid) : null;
  const targetUsername = typeof rawName === "string" ? rawName.trim() : "";

  if (rawUuid && !targetUuid) {
    return corsJson(400, { ok: false, error: "Invalid uuid parameter" });
  }
  if (!targetUuid && !NAME_RE.test(targetUsername)) {
    return corsJson(400, { ok: false, error: "Missing valid name or uuid parameter" });
  }

  const outcome = await fetchOrCacheKuudra(targetUuid, targetUsername, env, hypixelKey);
  if (!outcome.ok) {
    const headers = outcome.retryAfter ? { "Retry-After": outcome.retryAfter } : undefined;
    return corsJson(outcome.status, { ok: false, error: outcome.error }, headers);
  }
  return corsJson(200, { ok: true, cached: outcome.cached, data: outcome.data });
}

async function extractHypixelKuudraSummary(payload, targetUuid, targetUsername) {
  const profiles = Array.isArray(payload.profiles) ? payload.profiles : [];
  if (profiles.length === 0) return null;

  let selected = profiles.find((p) => p && p.selected === true);
  if (!selected) selected = profiles[0];
  if (!selected || !selected.members || typeof selected.members !== "object") return null;

  let member = null;
  for (const [k, v] of Object.entries(selected.members)) {
    if (normalizeCompactUuid(k) === targetUuid && v && typeof v === "object") {
      member = v;
      break;
    }
  }
  if (!member) return null;

  const tiersObj = member?.nether_island_player_data?.kuudra_completed_tiers || {};
  const completions = {
    basic: Math.max(0, Math.floor(Number(tiersObj.none) || 0)),
    hot: Math.max(0, Math.floor(Number(tiersObj.hot) || 0)),
    burning: Math.max(0, Math.floor(Number(tiersObj.burning) || 0)),
    fiery: Math.max(0, Math.floor(Number(tiersObj.fiery) || 0)),
    infernal: Math.max(0, Math.floor(Number(tiersObj.infernal) || 0)),
  };

  const magicalPower = Math.max(0, Math.floor(Number(member?.accessory_bag_storage?.highest_magical_power) || 0));
  const inv = member.inventory && typeof member.inventory === "object" ? member.inventory : null;
  const invData = typeof inv?.inv_contents?.data === "string" ? inv.inv_contents.data : "";
  const inventoryApiOn = invData.length > 0;

  let hasRendTerm = false;
  let hasRendBone = false;
  let hasTerminator = false;
  let hasWitherBlade = false;
  let hasHollowWand = false;
  let hollowMask = 0;
  let hasPickaxe = false;

  if (inventoryApiOn && inv) {
    const blobs = [invData];
    if (typeof inv?.inv_armor?.data === "string" && inv.inv_armor.data.length > 0) {
      blobs.push(inv.inv_armor.data);
    }
    if (typeof inv?.ender_chest_contents?.data === "string" && inv.ender_chest_contents.data.length > 0) {
      blobs.push(inv.ender_chest_contents.data);
    }
    if (typeof inv?.wardrobe_contents?.data === "string" && inv.wardrobe_contents.data.length > 0) {
      blobs.push(inv.wardrobe_contents.data);
    }
    if (typeof inv?.personal_vault_contents?.data === "string" && inv.personal_vault_contents.data.length > 0) {
      blobs.push(inv.personal_vault_contents.data);
    }
    if (inv.backpack_contents && typeof inv.backpack_contents === "object") {
      for (const entry of Object.values(inv.backpack_contents)) {
        if (typeof entry?.data === "string" && entry.data.length > 0) {
          blobs.push(entry.data);
        }
      }
    }

    for (const b64 of blobs) {
      const bytes = await decompressBase64GzipNbt(b64);
      if (!bytes) continue;
      const scanned = scanSkyblockNbtItems(bytes);
      if (scanned.hasRendTerm) hasRendTerm = true;
      if (scanned.hasRendBone) hasRendBone = true;
      if (scanned.hasTerminator) hasTerminator = true;
      if (scanned.hasWitherBlade) hasWitherBlade = true;
      if (scanned.hasHollowWand) hasHollowWand = true;
      if (scanned.hasPickaxe) hasPickaxe = true;
      hollowMask |= scanned.hollowMask;
      if (hasRendTerm && hasRendBone && hasTerminator && hasWitherBlade && hasHollowWand && hollowMask === 15 && hasPickaxe) break;
    }
  }

  const canStun = hasHollowWand && hollowMask === 15 && hasPickaxe;

  return {
    username: targetUsername,
    uuid: targetUuid,
    completions,
    magicalPower,
    inventoryApiOn,
    hasRendTerm,
    hasRendBone,
    hasTerminator,
    hasWitherBlade,
    canStun,
  };
}

async function resolveMinecraftUuidCached(username, env) {
  const lower = username.toLowerCase();
  const cacheKey = `uuid:${lower}`;
  const cached = await readCatacombsCache(env, cacheKey);
  if (cached && cached.uuid && cached.username) {
    return { ok: true, uuid: cached.uuid, username: cached.username };
  }

  try {
    const mojangRes = await fetch(`https://api.mojang.com/users/profiles/minecraft/${encodeURIComponent(username)}`, {
      method: "GET",
      headers: { "User-Agent": "Wish-Cosmetics-Worker/1.1.8", Accept: "application/json" },
      signal: AbortSignal.timeout(4000),
    });
    if (mojangRes.status === 200) {
      const profile = await mojangRes.json().catch(() => null);
      const compact = profile && typeof profile.id === "string" ? normalizeCompactUuid(profile.id) : null;
      const canonical = profile && typeof profile.name === "string" ? profile.name.trim() : username;
      if (compact) {
        await writeCatacombsCache(env, cacheKey, { uuid: compact, username: canonical }, UUID_CACHE_TTL_MS);
        return { ok: true, uuid: compact, username: canonical };
      }
    }
    if (mojangRes.status === 404 || mojangRes.status === 204) {
      return { ok: false, status: 404, error: `Minecraft player '${username}' not found` };
    }
  } catch {
  }

  try {
    const pdbRes = await fetch(`https://playerdb.co/api/player/minecraft/${encodeURIComponent(username)}`, {
      method: "GET",
      headers: { "User-Agent": "Wish-Cosmetics-Worker/1.1.8", Accept: "application/json" },
      signal: AbortSignal.timeout(4000),
    });
    if (pdbRes.status === 200) {
      const body = await pdbRes.json().catch(() => null);
      const player = body?.data?.player;
      const compact = player && typeof player.raw_id === "string" ? normalizeCompactUuid(player.raw_id) : null;
      const canonical = player && typeof player.username === "string" ? player.username.trim() : username;
      if (compact) {
        await writeCatacombsCache(env, cacheKey, { uuid: compact, username: canonical }, UUID_CACHE_TTL_MS);
        return { ok: true, uuid: compact, username: canonical };
      }
    }
    if (pdbRes.status === 400 || pdbRes.status === 404 || pdbRes.status === 500) {
      return { ok: false, status: 404, error: `Minecraft player '${username}' not found` };
    }
  } catch {
  }

  return { ok: false, status: 502, error: "Could not resolve Minecraft UUID" };
}

async function extractHypixelCatacombsSummary(root, compactUuid, username) {
  const profiles = Array.isArray(root?.profiles) ? root.profiles : [];
  if (profiles.length === 0) return null;

  let chosenProfile = null;
  let chosenMember = null;
  let bestXp = -1;

  for (const profile of profiles) {
    if (!profile || typeof profile !== "object" || !profile.members || typeof profile.members !== "object") continue;
    let member = profile.members[compactUuid];
    if (!member) {
      for (const [k, v] of Object.entries(profile.members)) {
        if (normalizeCompactUuid(k) === compactUuid && v && typeof v === "object") {
          member = v;
          break;
        }
      }
    }
    if (!member || typeof member !== "object") continue;

    if (profile.selected === true) {
      chosenProfile = profile;
      chosenMember = member;
      break;
    }
    const xp = Number(member?.dungeons?.dungeon_types?.catacombs?.experience || 0);
    if (!chosenProfile || xp > bestXp) {
      chosenProfile = profile;
      chosenMember = member;
      bestXp = xp;
    }
  }

  if (!chosenProfile || !chosenMember) return null;
  const dungeonTypes = chosenMember?.dungeons?.dungeon_types;
  if (!dungeonTypes || typeof dungeonTypes !== "object") return null;

  const catacombs = dungeonTypes.catacombs;
  const master = dungeonTypes.master_catacombs;
  if (!catacombs && !master) return null;

  const catacombsXp = Math.max(0, Number(catacombs?.experience || 0) || 0);
  let highestRegularFloor = Number.isInteger(catacombs?.highest_tier_completed) ? catacombs.highest_tier_completed : -1;
  let highestMasterFloor = Number.isInteger(master?.highest_tier_completed) ? master.highest_tier_completed : -1;

  const completions = {};
  highestRegularFloor = Math.max(highestRegularFloor, collectCompletions(catacombs?.tier_completions, false, completions));
  highestMasterFloor = Math.max(highestMasterFloor, collectCompletions(master?.tier_completions, true, completions));

  const gearBoosts = await detectGearCatacombsBoosts(chosenMember);
  const bonzoShardLevel = extractEpicShardLevel(chosenMember, ["catacombs_explorer", "shard_bonzo", "bonzo", "e51"]);
  const catacombsGraduateLevel = extractEpicShardLevel(chosenMember, ["catacombs_graduate", "shard_scarf", "scarf", "e54"]);

  const playerClasses = chosenMember?.dungeons?.player_classes;
  const classXp = {
    archer: Math.max(0, Number(playerClasses?.archer?.experience || 0) || 0),
    berserk: Math.max(0, Number(playerClasses?.berserk?.experience || 0) || 0),
    healer: Math.max(0, Number(playerClasses?.healer?.experience || 0) || 0),
    mage: Math.max(0, Number(playerClasses?.mage?.experience || 0) || 0),
    tank: Math.max(0, Number(playerClasses?.tank?.experience || 0) || 0),
  };

  const perks = chosenMember?.player_data?.perks || chosenMember?.perks || {};
  const classPerks = {
    archer: clampPerkLevel(perks.toxophilite),
    berserk: clampPerkLevel(perks.unbridled_rage),
    healer: clampPerkLevel(perks.heart_of_gold),
    mage: clampPerkLevel(perks.cold_efficiency),
    tank: clampPerkLevel(perks.diamond_in_the_rough),
  };

  return {
    uuid: compactUuid,
    username,
    profileName: typeof chosenProfile.cute_name === "string" ? chosenProfile.cute_name : "",
    catacombsXp,
    highestRegularFloor,
    highestMasterFloor,
    completions,
    hasExpertRing: gearBoosts.hasExpertRing,
    scarfAccessoryTier: gearBoosts.scarfAccessoryTier,
    hecatombLevel: gearBoosts.hecatombLevel,
    bonzoShardLevel,
    catacombsGraduateLevel,
    classXp,
    classPerks,
  };
}

const EPIC_SHARD_CUMULATIVE = [1, 2, 4, 6, 9, 12, 16, 20, 25, 32];

function clampPerkLevel(raw) {
  return Math.max(0, Math.min(5, Math.floor(Number(raw) || 0)));
}

function extractEpicShardLevel(member, candidateKeys) {
  const stacks = member?.attributes?.stacks;
  if (!stacks || typeof stacks !== "object") {
    return 0;
  }
  let syphoned;
  for (const key of candidateKeys) {
    if (stacks[key] !== undefined) {
      syphoned = stacks[key];
      break;
    }
  }
  if (syphoned === undefined) {
    const keySet = new Set(candidateKeys);
    for (const [k, v] of Object.entries(stacks)) {
      if (keySet.has(k.toLowerCase())) {
        syphoned = v;
        break;
      }
    }
  }
  const count = Math.max(0, Math.floor(Number(syphoned) || 0));
  let level = 0;
  for (let i = 0; i < EPIC_SHARD_CUMULATIVE.length; i++) {
    if (count >= EPIC_SHARD_CUMULATIVE[i]) {
      level = i + 1;
    } else {
      break;
    }
  }
  return level;
}

let cachedElectionBonus = null;
let cachedElectionFetchedAt = 0;

async function getActiveMayorCatacombsBonus(env) {
  const now = Date.now();
  if (cachedElectionBonus !== null && now - cachedElectionFetchedAt < ELECTION_CACHE_TTL_MS) {
    return cachedElectionBonus;
  }
  const dbCached = await readCatacombsCache(env, "election:current");
  if (dbCached && typeof dbCached.bonusRatio === "number") {
    cachedElectionBonus = dbCached.bonusRatio;
    cachedElectionFetchedAt = now;
    return cachedElectionBonus;
  }

  let bonusRatio = 0;
  try {
    const res = await fetch("https://api.hypixel.net/v2/resources/skyblock/election", {
      method: "GET",
      headers: { "User-Agent": "Wish-Cosmetics-Worker/1.1.8", Accept: "application/json" },
      signal: AbortSignal.timeout(4000),
    });
    if (res.status === 200) {
      const election = await res.json().catch(() => null);
      bonusRatio = extractMayorSkillXpBonus(election);
      cachedElectionBonus = bonusRatio;
      cachedElectionFetchedAt = now;
      await writeCatacombsCache(env, "election:current", { bonusRatio }, ELECTION_CACHE_TTL_MS);
    }
  } catch {
  }
  return bonusRatio;
}

function extractMayorSkillXpBonus(election) {
  if (!election || election.success !== true || !election.mayor || typeof election.mayor !== "object") {
    return 0;
  }
  const mayor = election.mayor;
  const perks = Array.isArray(mayor.perks) ? [...mayor.perks] : [];
  if (mayor.minister && mayor.minister.perk && typeof mayor.minister.perk === "object") {
    perks.push(mayor.minister.perk);
  }
  for (const perk of perks) {
    if (!perk || typeof perk !== "object") continue;
    const name = typeof perk.name === "string" ? perk.name.toLowerCase() : "";
    const desc = typeof perk.description === "string" ? perk.description.replace(/§./g, "").toLowerCase() : "";
    if (name.includes("moar skillz") || (desc.includes("50%") && desc.includes("skill experience"))) {
      return 0.50;
    }
  }
  if (typeof mayor.name === "string" && mayor.name.trim().toLowerCase() === "derpy" && perks.length === 0) {
    return 0.50;
  }
  return 0;
}

async function detectGearCatacombsBoosts(member) {
  const result = { hasExpertRing: false, scarfAccessoryTier: 0, hecatombLevel: 0 };
  if (!member || typeof member !== "object") return result;

  const talismanB64 = member.inventory?.bag_contents?.talisman_bag?.data || member.talisman_bag?.data || "";
  const armorB64 = member.inventory?.inv_armor?.data || member.inv_armor?.data || "";
  const wardrobeB64 = member.inventory?.wardrobe_contents?.data || member.wardrobe_contents?.data || "";
  const invB64 = member.inventory?.inv_contents?.data || member.inv_contents?.data || "";

  const containers = [
    { b64: talismanB64, checkAccessories: true, checkHecatomb: false },
    { b64: armorB64, checkAccessories: false, checkHecatomb: true },
    { b64: wardrobeB64, checkAccessories: false, checkHecatomb: true },
    { b64: invB64, checkAccessories: true, checkHecatomb: true },
  ];

  await Promise.all(
    containers.map(async ({ b64, checkAccessories, checkHecatomb }) => {
      if (typeof b64 !== "string" || !b64) return;
      const bytes = await decompressBase64GzipNbt(b64);
      if (!bytes) return;
      const found = scanSkyblockNbtItems(bytes);
      if (checkAccessories) {
        if (found.hasExpertRing) {
          result.hasExpertRing = true;
        }
        if (found.scarfAccessoryTier > result.scarfAccessoryTier) {
          result.scarfAccessoryTier = found.scarfAccessoryTier;
        }
      }
      if (checkHecatomb && found.hecatombLevel > result.hecatombLevel) {
        result.hecatombLevel = found.hecatombLevel;
      }
    })
  );

  return result;
}

async function decompressBase64GzipNbt(b64) {
  const compressed = decodeBase64Bytes(b64);
  if (!compressed || compressed.length === 0 || typeof DecompressionStream === "undefined") {
    return null;
  }
  try {
    const ds = new DecompressionStream("gzip");
    const stream = new Blob([compressed]).stream().pipeThrough(ds);
    const reader = stream.getReader();
    const chunks = [];
    let total = 0;
    while (true) {
      const { done, value } = await reader.read();
      if (done) break;
      if (!value || value.byteLength === 0) continue;
      total += value.byteLength;
      if (total > MAX_NBT_GZIP_DECOMPRESSED_BYTES) {
        await reader.cancel().catch(() => {});
        return null;
      }
      chunks.push(value);
    }
    const out = new Uint8Array(total);
    let pos = 0;
    for (const chunk of chunks) {
      out.set(chunk, pos);
      pos += chunk.byteLength;
    }
    return out;
  } catch {
    return null;
  }
}

function isKuudraStunPickaxeId(itemId) {
  return itemId.includes("PICKAXE")
    || itemId.includes("PICKONIMBUS")
    || itemId.includes("DRILL")
    || itemId === "GEMSTONE_GAUNTLET"
    || itemId === "STONK";
}

function scanSkyblockNbtItems(bytes) {
  const out = {
    hasExpertRing: false,
    scarfAccessoryTier: 0,
    hecatombLevel: 0,
    hasRendTerm: false,
    hasRendBone: false,
    hasTerminator: false,
    hasWitherBlade: false,
    hasHollowWand: false,
    hollowMask: 0,
    hasPickaxe: false,
  };
  if (!(bytes instanceof Uint8Array) || bytes.length < 3) return out;

  const view = new DataView(bytes.buffer, bytes.byteOffset, bytes.byteLength);
  const decoder = new TextDecoder("utf-8", { fatal: false });
  const state = { offset: 0 };

  function readU8() {
    if (state.offset >= bytes.length) throw new Error("EOF");
    return bytes[state.offset++];
  }

  function readU16() {
    if (state.offset + 2 > bytes.length) throw new Error("EOF");
    const v = view.getUint16(state.offset, false);
    state.offset += 2;
    return v;
  }

  function readI32() {
    if (state.offset + 4 > bytes.length) throw new Error("EOF");
    const v = view.getInt32(state.offset, false);
    state.offset += 4;
    return v;
  }

  function skipBytes(n) {
    if (n < 0 || state.offset + n > bytes.length) throw new Error("EOF");
    state.offset += n;
  }

  function readString() {
    const len = readU16();
    if (state.offset + len > bytes.length) throw new Error("EOF");
    const str = decoder.decode(bytes.subarray(state.offset, state.offset + len));
    state.offset += len;
    return str;
  }

  function readNumberPayload(tagId) {
    switch (tagId) {
      case 1: {
        const v = view.getInt8(state.offset);
        state.offset += 1;
        return v;
      }
      case 2: {
        const v = view.getInt16(state.offset, false);
        state.offset += 2;
        return v;
      }
      case 3:
        return readI32();
      case 4: {
        const v = Number(view.getBigInt64(state.offset, false));
        state.offset += 8;
        return v;
      }
      case 5: {
        const v = view.getFloat32(state.offset, false);
        state.offset += 4;
        return v;
      }
      case 6: {
        const v = view.getFloat64(state.offset, false);
        state.offset += 8;
        return v;
      }
      default:
        return null;
    }
  }

  function walkTagPayload(tagId, inExtraAttrs, inEnchants, depth, extraCtx) {
    if (depth > 32) throw new Error("Depth");
    switch (tagId) {
      case 0:
        return;
      case 1:
        skipBytes(1);
        return;
      case 2:
        skipBytes(2);
        return;
      case 3:
      case 5:
        skipBytes(4);
        return;
      case 4:
      case 6:
        skipBytes(8);
        return;
      case 7: {
        const len = readI32();
        if (len > 0) skipBytes(len);
        return;
      }
      case 8: {
        const len = readU16();
        skipBytes(len);
        return;
      }
      case 9: {
        const elemId = readU8();
        const count = readI32();
        for (let i = 0; i < count; i++) {
          walkTagPayload(elemId, inExtraAttrs, inEnchants, depth + 1, extraCtx);
        }
        return;
      }
      case 10: {
        const ctx = (inExtraAttrs && !inEnchants && !extraCtx) ? { itemId: "", hasRend: false } : extraCtx;
        while (true) {
          const childId = readU8();
          if (childId === 0) break;
          const name = readString();
          if (inExtraAttrs && name === "id" && childId === 8) {
            const itemId = readString();
            if (ctx) ctx.itemId = itemId;
            if (itemId === "CATACOMBS_EXPERT_RING") {
              out.hasExpertRing = true;
            } else if (itemId === "SCARF_GRIMOIRE") {
              out.scarfAccessoryTier = Math.max(out.scarfAccessoryTier, 3);
            } else if (itemId === "SCARF_THESIS") {
              out.scarfAccessoryTier = Math.max(out.scarfAccessoryTier, 2);
            } else if (itemId === "SCARF_STUDIES") {
              out.scarfAccessoryTier = Math.max(out.scarfAccessoryTier, 1);
            } else if (itemId === "TERMINATOR" || itemId === "STARRED_TERMINATOR") {
              out.hasTerminator = true;
            } else if (itemId === "HYPERION" || itemId === "ASTRAEA" || itemId === "SCYLLA" || itemId === "VALKYRIE") {
              out.hasWitherBlade = true;
            } else if (itemId === "HOLLOW_WAND") {
              out.hasHollowWand = true;
            } else if (isKuudraStunPickaxeId(itemId)) {
              out.hasPickaxe = true;
            } else if (itemId.includes("HOLLOW_")) {
              if (itemId.endsWith("_HELMET")) out.hollowMask |= 1;
              else if (itemId.endsWith("_CHESTPLATE")) out.hollowMask |= 2;
              else if (itemId.endsWith("_LEGGINGS")) out.hollowMask |= 4;
              else if (itemId.endsWith("_BOOTS")) out.hollowMask |= 8;
            }
          } else if (inEnchants && name === "hecatomb" && childId >= 1 && childId <= 6) {
            const lvl = Math.max(0, Math.min(10, Math.floor(readNumberPayload(childId) || 0)));
            if (lvl > out.hecatombLevel) {
              out.hecatombLevel = lvl;
            }
          } else if (inEnchants && name === "ultimate_rend" && childId >= 1 && childId <= 6) {
            const lvl = Math.floor(readNumberPayload(childId) || 0);
            if (lvl >= 1 && ctx) {
              ctx.hasRend = true;
            }
          } else if (childId === 10) {
            const nextExtra = name === "ExtraAttributes" || name === "minecraft:custom_data";
            const nextEnchants = inExtraAttrs && name === "enchantments";
            walkTagPayload(10, nextExtra, nextEnchants, depth + 1, nextExtra ? { itemId: "", hasRend: false } : (nextEnchants ? ctx : null));
          } else {
            walkTagPayload(childId, inExtraAttrs, inEnchants, depth + 1, ctx);
          }
        }
        if (inExtraAttrs && !inEnchants && ctx && ctx.hasRend) {
          if (ctx.itemId === "TERMINATOR" || ctx.itemId === "STARRED_TERMINATOR") out.hasRendTerm = true;
          else if (ctx.itemId === "BONE_BOOMERANG" || ctx.itemId === "STARRED_BONE_BOOMERANG") out.hasRendBone = true;
        }
        return;
      }
      case 11: {
        const len = readI32();
        if (len > 0) skipBytes(len * 4);
        return;
      }
      case 12: {
        const len = readI32();
        if (len > 0) skipBytes(len * 8);
        return;
      }
      default:
        throw new Error(`Unknown NBT tag ${tagId}`);
    }
  }

  try {
    const rootTag = readU8();
    if (rootTag !== 10) return out;
    readString();
    walkTagPayload(10, false, false, 0, null);
  } catch {
  }
  return out;
}

function collectCompletions(tierObj, isMaster, out) {
  if (!tierObj || typeof tierObj !== "object") return -1;
  let maxTier = -1;
  for (const [rawKey, rawVal] of Object.entries(tierObj)) {
    if (rawKey === "total") continue;
    let tierStr = rawKey.toLowerCase().trim();
    if (tierStr === "entrance") tierStr = "0";
    else if (tierStr.startsWith("tier_")) tierStr = tierStr.slice(5);
    const tier = Number(tierStr);
    if (!Number.isInteger(tier) || tier < (isMaster ? 1 : 0) || tier > 7) continue;
    const count = Math.floor(Number(rawVal) || 0);
    if (count > 0) {
      const floorKey = isMaster ? `m${tier}` : (tier === 0 ? "e" : `f${tier}`);
      out[floorKey] = count;
      if (tier > maxTier) maxTier = tier;
    }
  }
  return maxTier;
}

async function readCatacombsCache(env, cacheKey) {
  if (!env || !env.COSMETICS_DB) return null;
  try {
    const row = await env.COSMETICS_DB
      .prepare("SELECT payload FROM hypixel_catacombs_cache WHERE cache_key = ? AND expires_at > ?")
      .bind(cacheKey, Date.now())
      .first();
    if (!row || typeof row.payload !== "string") return null;
    return JSON.parse(row.payload);
  } catch {
    return null;
  }
}

async function writeCatacombsCache(env, cacheKey, value, ttlMs) {
  if (!env || !env.COSMETICS_DB) return;
  const now = Date.now();
  try {
    await env.COSMETICS_DB
      .prepare(
        `INSERT INTO hypixel_catacombs_cache (cache_key, payload, updated_at, expires_at)
         VALUES (?, ?, ?, ?)
         ON CONFLICT(cache_key) DO UPDATE SET
           payload = excluded.payload,
           updated_at = excluded.updated_at,
           expires_at = excluded.expires_at`
      )
      .bind(cacheKey, JSON.stringify(value), now, now + ttlMs)
      .run();
  } catch {
  }
}

function buildSanitizedPlayerRecord(uuid, username, body, now) {
  const record = {
    uuid: formatDashedUuid(uuid),
    username,
    wing: clampCosmeticId(body.wing !== undefined ? body.wing : body.back),
    halo: clampCosmeticId(body.halo !== undefined ? body.halo : body.hat),
    particle: clampCosmeticId(body.particle),
    cosmeticColor: normalizeColor(body.cosmeticColor),
    updatedAt: now,
  };

  const nameColor = normalizeNameColor(body.color);
  if (nameColor !== undefined) record.color = nameColor;
  const font = clampOptionalInt(body.font, 0, 31);
  if (font !== undefined) record.font = font;
  const animSpeed = clampOptionalNum(body.animSpeed, 0.01, 10.0);
  if (animSpeed !== undefined) record.animSpeed = animSpeed;
  const scaleX = clampOptionalNum(body.scaleX, -5.0, 5.0);
  if (scaleX !== undefined) record.scaleX = scaleX;
  const scaleY = clampOptionalNum(body.scaleY, -5.0, 5.0);
  if (scaleY !== undefined) record.scaleY = scaleY;
  const scaleZ = clampOptionalNum(body.scaleZ, -5.0, 5.0);
  if (scaleZ !== undefined) record.scaleZ = scaleZ;
  const spinSpeedY = clampOptionalNum(body.spinSpeedY, -20.0, 20.0);
  if (spinSpeedY !== undefined) record.spinSpeedY = spinSpeedY;
  const remoteBack = normalizeRemoteCosmeticId(body.remoteBack);
  if (remoteBack !== undefined) record.remoteBack = remoteBack;
  const remoteHat = normalizeRemoteCosmeticId(body.remoteHat);
  if (remoteHat !== undefined) record.remoteHat = remoteHat;
  return record;
}

function normalizeRemoteCosmeticId(raw) {
  if (typeof raw !== "string") return undefined;
  const cleaned = raw.trim().toLowerCase();
  return REMOTE_COSMETIC_ID_RE.test(cleaned) ? cleaned : undefined;
}

async function handleDirectory(env) {
  const now = Date.now();
  const queryResult = await env.COSMETICS_DB
    .prepare("SELECT payload FROM players WHERE expires_at > ? ORDER BY updated_at DESC LIMIT ?")
    .bind(now, MAX_DIRECTORY_PLAYERS)
    .all();

  const players = {};
  const rows = Array.isArray(queryResult?.results) ? queryResult.results : [];
  for (const row of rows) {
    if (!row || typeof row.payload !== "string") continue;
    try {
      const entry = JSON.parse(row.payload);
      if (entry && entry.uuid) {
        players[entry.uuid] = entry;
      }
    } catch {
    }
  }
  return corsJson(200, { ok: true, players }, { "Cache-Control": "public, max-age=15" });
}

async function handleQuery(request, env) {
  const body = await readJsonSafe(request);
  if (!body || !Array.isArray(body.uuids)) {
    return corsJson(400, { ok: false, error: "Missing uuids array" });
  }

  const uniqueUuids = [];
  const seen = new Set();
  for (const raw of body.uuids) {
    const clean = normalizeCompactUuid(raw);
    if (clean && !seen.has(clean)) {
      seen.add(clean);
      uniqueUuids.push(clean);
      if (uniqueUuids.length >= MAX_BATCH_UUIDS) break;
    }
  }

  if (uniqueUuids.length === 0) {
    return corsJson(200, { ok: true, players: {} });
  }

  const placeholders = uniqueUuids.map(() => "?").join(", ");
  const now = Date.now();
  const queryResult = await env.COSMETICS_DB
    .prepare(`SELECT payload FROM players WHERE uuid IN (${placeholders}) AND expires_at > ?`)
    .bind(...uniqueUuids, now)
    .all();

  const players = {};
  const rows = Array.isArray(queryResult?.results) ? queryResult.results : [];
  for (const row of rows) {
    if (!row || typeof row.payload !== "string") continue;
    try {
      const entry = JSON.parse(row.payload);
      if (entry && entry.uuid) {
        players[entry.uuid] = entry;
      }
    } catch {
    }
  }
  return corsJson(200, { ok: true, players });
}

async function verifyMojangCertificateAndChallenge(compactUuid, serverId, cert, challengeSignatureB64) {
  if (!cert || typeof cert !== "object") {
    return { ok: false, error: "Missing Mojang certificate" };
  }
  const publicKeyB64 = typeof cert.publicKey === "string" ? cert.publicKey.trim() : "";
  const keySigB64 = typeof cert.keySignature === "string" ? cert.keySignature.trim() : "";
  const expiresAtMs = Number(cert.expiresAtMs);
  if (!publicKeyB64 || !keySigB64 || publicKeyB64.length > 2048 || keySigB64.length > 2048) {
    return { ok: false, error: "Malformed Mojang certificate fields" };
  }
  if (!Number.isSafeInteger(expiresAtMs) || expiresAtMs <= Date.now() - 60_000) {
    return { ok: false, error: "Mojang certificate expired" };
  }
  const cleanChallengeSig = challengeSignatureB64.trim();
  if (!cleanChallengeSig || cleanChallengeSig.length > 2048) {
    return { ok: false, error: "Malformed challenge signature" };
  }

  const publicKeyBytes = decodeBase64Bytes(publicKeyB64);
  const keySigBytes = decodeBase64Bytes(keySigB64);
  const challengeSigBytes = decodeBase64Bytes(cleanChallengeSig);
  if (!publicKeyBytes || !keySigBytes || !challengeSigBytes || publicKeyBytes.length < 64) {
    return { ok: false, error: "Invalid base64 certificate encoding" };
  }

  const certPayload = new Uint8Array(24 + publicKeyBytes.length);
  for (let i = 0; i < 16; i++) {
    certPayload[i] = parseInt(compactUuid.slice(i * 2, i * 2 + 2), 16);
  }
  new DataView(certPayload.buffer).setBigInt64(16, BigInt(expiresAtMs), false);
  certPayload.set(publicKeyBytes, 24);

  const rootKeys = await getMojangPlayerCertificateKeys();
  let certTrusted = false;
  for (const rootKey of rootKeys) {
    try {
      if (await crypto.subtle.verify("RSASSA-PKCS1-v1_5", rootKey, keySigBytes, certPayload)) {
        certTrusted = true;
        break;
      }
    } catch {
    }
  }
  if (!certTrusted) {
    return { ok: false, error: "Mojang certificate signature invalid" };
  }

  try {
    const playerKey = await crypto.subtle.importKey(
      "spki",
      publicKeyBytes,
      { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" },
      false,
      ["verify"]
    );
    const challengeMsg = new TextEncoder().encode(`wish-cosmetic-cert:${compactUuid}:${serverId}`);
    const challengeValid = await crypto.subtle.verify("RSASSA-PKCS1-v1_5", playerKey, challengeSigBytes, challengeMsg);
    if (!challengeValid) {
      return { ok: false, error: "Challenge signature invalid" };
    }
    return { ok: true };
  } catch {
    return { ok: false, error: "Invalid player public key" };
  }
}

async function getMojangPlayerCertificateKeys() {
  const now = Date.now();
  if (cachedCertKeys && cachedCertKeys.length > 0 && now - cachedCertKeysFetchedAt < PUBLIC_KEYS_CACHE_TTL_MS) {
    return cachedCertKeys;
  }

  const keyB64Set = new Set(MOJANG_FALLBACK_CERT_KEYS_B64);
  try {
    const res = await fetch(MOJANG_PUBLIC_KEYS_URL, {
      method: "GET",
      headers: {
        "User-Agent": "Wish-Cosmetics-Worker/1.1.7",
        Accept: "application/json",
      },
      signal: AbortSignal.timeout(3000),
    });
    if (res.status === 200) {
      const data = await res.json().catch(() => null);
      if (data && Array.isArray(data.playerCertificateKeys)) {
        for (const entry of data.playerCertificateKeys) {
          if (entry && typeof entry.publicKey === "string" && entry.publicKey.trim()) {
            keyB64Set.add(entry.publicKey.trim());
          }
        }
      }
    }
  } catch {
  }

  const imported = [];
  for (const b64 of keyB64Set) {
    const spki = decodeBase64Bytes(b64);
    if (!spki) continue;
    try {
      const key = await crypto.subtle.importKey(
        "spki",
        spki,
        { name: "RSASSA-PKCS1-v1_5", hash: "SHA-1" },
        false,
        ["verify"]
      );
      imported.push(key);
    } catch {
    }
  }
  if (imported.length > 0) {
    cachedCertKeys = imported;
    cachedCertKeysFetchedAt = now;
  }
  return imported;
}

function decodeBase64Bytes(b64) {
  try {
    const bin = atob(b64);
    const out = new Uint8Array(bin.length);
    for (let i = 0; i < bin.length; i++) {
      out[i] = bin.charCodeAt(i);
    }
    return out;
  } catch {
    return null;
  }
}

async function verifyMojangHasJoined(expectedCompactUuid, username, serverId) {
  const url =
    `https://sessionserver.mojang.com/session/minecraft/hasJoined` +
    `?username=${encodeURIComponent(username)}&serverId=${encodeURIComponent(serverId)}`;
  let lastStatus = 0;
  for (let attempt = 0; attempt < 2; attempt++) {
    try {
      const res = await fetch(url, {
        method: "GET",
        headers: {
          "User-Agent": "Wish-Cosmetics-Worker/1.1.7",
          Accept: "application/json",
        },
        signal: AbortSignal.timeout(4000),
      });
      lastStatus = res.status;
      if (res.status === 200) {
        const profile = await res.json().catch(() => null);
        if (!profile || typeof profile.id !== "string") {
          return { ok: false, status: 200 };
        }
        return { ok: normalizeCompactUuid(profile.id) === expectedCompactUuid, status: 200 };
      }
      if (res.status !== 204 || attempt === 1) {
        return { ok: false, status: res.status };
      }
      await new Promise((resolve) => setTimeout(resolve, 250));
    } catch {
      lastStatus = 0;
      if (attempt === 1) {
        return { ok: false, status: 0 };
      }
    }
  }
  return { ok: false, status: lastStatus };
}

function mojangSignedHex(bytes) {
  const negative = (bytes[0] & 0x80) !== 0;
  const working = new Uint8Array(bytes);
  if (negative) {
    let carry = 1;
    for (let i = working.length - 1; i >= 0; i--) {
      const inverted = (~working[i]) & 0xff;
      const sum = inverted + carry;
      working[i] = sum & 0xff;
      carry = sum >> 8;
    }
  }
  const hex = toHex(working).replace(/^0+/, "") || "0";
  return negative ? `-${hex}` : hex;
}

async function signHmacToken(uuid, secret, ttlSec) {
  const exp = Math.floor(Date.now() / 1000) + ttlSec;
  const payload = `${uuid}.${exp}`;
  const sig = await hmacSha256Hex(payload, secret);
  return `${payload}.${sig}`;
}

async function verifyHmacToken(token, secret) {
  const parts = token.split(".");
  if (parts.length !== 3) return null;
  const [uuid, expStr, sig] = parts;
  if (!UUID_RE.test(uuid)) return null;
  const exp = Number(expStr);
  if (!Number.isFinite(exp) || exp < Math.floor(Date.now() / 1000)) return null;
  const expectedSig = await hmacSha256Hex(`${uuid}.${expStr}`, secret);
  return constantTimeEqual(sig, expectedSig) ? uuid : null;
}

async function hmacSha256Hex(data, secret) {
  const keyData = new TextEncoder().encode(secret);
  const key = await crypto.subtle.importKey(
    "raw",
    keyData,
    { name: "HMAC", hash: "SHA-256" },
    false,
    ["sign"]
  );
  const sigBuf = await crypto.subtle.sign("HMAC", key, new TextEncoder().encode(data));
  return toHex(new Uint8Array(sigBuf));
}

function constantTimeEqual(a, b) {
  if (typeof a !== "string" || typeof b !== "string" || a.length !== b.length) return false;
  let diff = 0;
  for (let i = 0; i < a.length; i++) {
    diff |= a.charCodeAt(i) ^ b.charCodeAt(i);
  }
  return diff === 0;
}

function normalizeCompactUuid(raw) {
  if (typeof raw !== "string") return null;
  const compact = raw.replace(/-/g, "").trim().toLowerCase();
  return UUID_RE.test(compact) ? compact : null;
}

function formatDashedUuid(compact) {
  return `${compact.slice(0, 8)}-${compact.slice(8, 12)}-${compact.slice(12, 16)}-${compact.slice(16, 20)}-${compact.slice(20)}`;
}

function clampCosmeticId(val) {
  const n = Number(val);
  if (!Number.isInteger(n) || n < 0) return 0;
  return Math.min(12, n);
}

function normalizeColor(raw) {
  if (typeof raw !== "string") return null;
  const trimmed = raw.trim();
  return HEX_COLOR_RE.test(trimmed) ? trimmed.toUpperCase() : null;
}

function normalizeNameColor(raw) {
  if (typeof raw !== "string") return undefined;
  const clean = raw.replace(/[\x00-\x1f\x7f]/g, "").trim();
  if (clean.length === 0) return "";
  if (clean.length > 64) return undefined;
  if (clean.toUpperCase() === "CHROMA") return "CHROMA";
  if (clean.toUpperCase() === "AURORA") return "AURORA";
  if (HEX_COLOR_RE.test(clean)) return clean.toUpperCase();
  if (ANIM_COLOR_RE.test(clean)) {
    const parts = clean.split(":");
    return `${parts[0].toUpperCase()}:${parts[1].toUpperCase()}:${parts[2].toUpperCase()}`;
  }
  return undefined;
}

function clampOptionalInt(val, min, max) {
  if (val === null || val === undefined) return undefined;
  const n = Number(val);
  if (!Number.isInteger(n)) return undefined;
  return Math.max(min, Math.min(max, n));
}

function clampOptionalNum(val, min, max) {
  if (val === null || val === undefined) return undefined;
  const n = Number(val);
  if (!Number.isFinite(n)) return undefined;
  return Math.max(min, Math.min(max, n));
}

function toHex(bytes) {
  return Array.from(bytes, (b) => b.toString(16).padStart(2, "0")).join("");
}

async function readJsonSafe(request) {
  const len = Number(request.headers.get("content-length") || "0");
  if (len > MAX_BODY_BYTES) return null;
  const text = await request.text();
  if (text.length > MAX_BODY_BYTES) return null;
  try {
    return JSON.parse(text);
  } catch {
    return null;
  }
}

function corsJson(status, payload, extraHeaders = {}) {
  const headers = {
    "Access-Control-Allow-Origin": "*",
    "Access-Control-Allow-Methods": "GET, POST, OPTIONS",
    "Access-Control-Allow-Headers": "Content-Type, Authorization",
    ...extraHeaders,
  };
  if (payload === null) {
    return new Response(null, { status, headers });
  }
  return new Response(JSON.stringify(payload), {
    status,
    headers: { ...headers, "Content-Type": "application/json; charset=utf-8" },
  });
}
