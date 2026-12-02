const { test } = require("node:test");
const assert = require("node:assert/strict");
const {
  normalizeSudanesePhone,
  hashSecretScrypt,
  verifySecretScrypt,
  normalizeRecoveryCode,
  generateRecoveryCode,
  generateBwCode,
} = require("./authHelpers");

test("normalizeSudanesePhone accepts valid 09/01/+249 formats and rejects invalid", () => {
  assert.deepEqual(normalizeSudanesePhone("0912345678"), {
    canonical: "249912345678",
    display: "0912345678",
  });
  assert.deepEqual(normalizeSudanesePhone("+249 12-345-6789"), {
    canonical: "249123456789",
    display: "0123456789",
  });
  assert.deepEqual(normalizeSudanesePhone("00249964499266"), {
    canonical: "249964499266",
    display: "0964499266",
  });
  assert.equal(normalizeSudanesePhone("0512345678"), null);
  assert.equal(normalizeSudanesePhone("12345"), null);
  assert.equal(normalizeSudanesePhone("+201012345678"), null);
});

test("scrypt hashing verifies exact secret and rejects wrong secret or tampered hash", () => {
  const h1 = hashSecretScrypt("MyStrongPass123");
  const h2 = hashSecretScrypt("MyStrongPass123");
  assert.notEqual(h1, h2); // unique random salt per hash
  assert.equal(verifySecretScrypt("MyStrongPass123", h1), true);
  assert.equal(verifySecretScrypt("WrongPass123", h1), false);
  assert.equal(verifySecretScrypt("MyStrongPass123", h1.slice(0, -2) + "00"), false);
});

test("recovery codes & BW codes format properly", () => {
  const rec = generateRecoveryCode();
  assert.match(rec, /^[2-9A-Z]{4}-[2-9A-Z]{4}-[2-9A-Z]{4}$/);
  assert.equal(normalizeRecoveryCode(" ab23-cd45-ef67 "), "AB23CD45EF67");

  const bw = generateBwCode();
  assert.match(bw, /^BW-[1-9][0-9]{5}$/);
});
