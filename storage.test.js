const {
  assertFails,
  assertSucceeds,
  initializeTestEnvironment,
} = require("@firebase/rules-unit-testing");
const { deleteObject, getBytes, ref, uploadBytes } = require("firebase/storage");
const { after, before, beforeEach, test } = require("node:test");
const fs = require("node:fs");

const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_EMAIL = "msbfki115@gmail.com";
const [storageHost, storagePortText] = (
  process.env.FIREBASE_STORAGE_EMULATOR_HOST || "127.0.0.1:9199"
).split(":");

let testEnv;

before(async () => {
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    storage: {
      rules: fs.readFileSync("./storage.rules", "utf8"),
      host: storageHost,
      port: Number(storagePortText),
    },
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearStorage();
});

test("Storage: public ad reads, admin-only uploads, bounded media, and default deny", async () => {
  const bootstrapAdminStorage = testEnv
    .authenticatedContext("bootstrap_admin", {
      email: ADMIN_EMAIL,
      email_verified: true,
    })
    .storage();
  const customAdminStorage = testEnv
    .authenticatedContext("custom_admin", { admin: true })
    .storage();
  const citizenStorage = testEnv.authenticatedContext("citizen_1").storage();
  const anonymousStorage = testEnv.unauthenticatedContext().storage();

  const imageBytes = new Uint8Array([1, 2, 3, 4]);
  const adImage = ref(bootstrapAdminStorage, "ads/campaign.jpg");

  await assertSucceeds(
    uploadBytes(adImage, imageBytes, { contentType: "image/jpeg" })
  );
  await assertSucceeds(getBytes(ref(anonymousStorage, "ads/campaign.jpg")));

  await assertFails(
    uploadBytes(
      ref(citizenStorage, "ads/not-authorized.jpg"),
      imageBytes,
      { contentType: "image/jpeg" }
    )
  );
  await assertFails(
    uploadBytes(
      ref(anonymousStorage, "ads/anonymous.jpg"),
      imageBytes,
      { contentType: "image/jpeg" }
    )
  );

  await assertSucceeds(
    uploadBytes(
      ref(customAdminStorage, "ads/campaign.webm"),
      imageBytes,
      { contentType: "video/webm" }
    )
  );

  await assertFails(
    uploadBytes(
      ref(bootstrapAdminStorage, "ads/unsupported.svg"),
      imageBytes,
      { contentType: "image/svg+xml" }
    )
  );

  await assertFails(
    uploadBytes(
      ref(bootstrapAdminStorage, "ads/oversized.png"),
      new Uint8Array(10 * 1024 * 1024 + 1),
      { contentType: "image/png" }
    )
  );

  await assertFails(deleteObject(ref(citizenStorage, "ads/campaign.jpg")));
  await assertSucceeds(deleteObject(adImage));
  await assertFails(
    uploadBytes(
      ref(bootstrapAdminStorage, "user-uploads/private.jpg"),
      imageBytes,
      { contentType: "image/jpeg" }
    )
  );
});
