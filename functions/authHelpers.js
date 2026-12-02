const crypto = require("node:crypto");

const RECOVERY_ALPHABET = "23456789ABCDEFGHJKMNPQRSTUVWXYZ";
const SCRYPT_N = 16384;
const SCRYPT_R = 8;
const SCRYPT_P = 1;
const SCRYPT_KEYLEN = 64;

/**
 * Normalizes and validates Sudanese mobile numbers (09XXXXXXXX, 01XXXXXXXX, +2499XXXXXXXX, 2491XXXXXXXX).
 * Returns { canonical: "2499XXXXXXXX", display: "09XXXXXXXX" } or null if invalid.
 */
function normalizeSudanesePhone(raw) {
  if (typeof raw !== "string") return null;
  const digits = raw.replace(/[\s\-().+]/g, "");
  if (!digits) return null;

  let subscriber = null;
  if (/^00249(9|1)\d{8}$/.test(digits)) {
    subscriber = digits.slice(5);
  } else if (/^249(9|1)\d{8}$/.test(digits)) {
    subscriber = digits.slice(3);
  } else if (/^0(9|1)\d{8}$/.test(digits)) {
    subscriber = digits.slice(1);
  } else if (/^(9|1)\d{8}$/.test(digits)) {
    subscriber = digits;
  } else {
    return null;
  }

  return {
    canonical: `249${subscriber}`,
    display: `0${subscriber}`,
  };
}

function hashSecretScrypt(secret) {
  if (typeof secret !== "string" || secret.length < 4) {
    throw new Error("Secret too short for hashing");
  }
  const salt = crypto.randomBytes(16).toString("hex");
  const derived = crypto.scryptSync(secret, salt, SCRYPT_KEYLEN, {
    N: SCRYPT_N,
    r: SCRYPT_R,
    p: SCRYPT_P,
  });
  return `scrypt$${salt}$${derived.toString("hex")}`;
}

function verifySecretScrypt(secret, storedHash) {
  if (typeof secret !== "string" || typeof storedHash !== "string") return false;
  const parts = storedHash.split("$");
  if (parts.length !== 3 || parts[0] !== "scrypt") return false;
  const [, salt, hexDigest] = parts;
  if (!salt || !hexDigest) return false;
  const expectedBuf = Buffer.from(hexDigest, "hex");
  const actualBuf = crypto.scryptSync(secret, salt, expectedBuf.length, {
    N: SCRYPT_N,
    r: SCRYPT_R,
    p: SCRYPT_P,
  });
  if (actualBuf.length !== expectedBuf.length) return false;
  return crypto.timingSafeEqual(actualBuf, expectedBuf);
}

function normalizeRecoveryCode(raw) {
  if (typeof raw !== "string") return "";
  return raw.trim().toUpperCase().replace(/[^A-Z0-9]/g, "");
}

function generateRecoveryCode(groups = 3, groupLen = 4) {
  const chars = [];
  const total = groups * groupLen;
  for (let i = 0; i < total; i++) {
    const idx = crypto.randomInt(0, RECOVERY_ALPHABET.length);
    chars.push(RECOVERY_ALPHABET[idx]);
  }
  const chunks = [];
  for (let i = 0; i < total; i += groupLen) {
    chunks.push(chars.slice(i, i + groupLen).join(""));
  }
  return chunks.join("-");
}

function generateBwCode() {
  return `BW-${crypto.randomInt(100000, 1000000)}`;
}

module.exports = {
  normalizeSudanesePhone,
  hashSecretScrypt,
  verifySecretScrypt,
  normalizeRecoveryCode,
  generateRecoveryCode,
  generateBwCode,
};
