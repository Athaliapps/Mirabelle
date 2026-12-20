const fs = require("fs");
const path = require("path");

async function checkRecipeImages(page, language, baseURL, output) {
  const labels =
    language === "fr"
      ? {
          search: "Rechercher pour ce lot",
          settings: "Réglages",
          entry: "Trouver les images manquantes (2)",
          save: "Enregistrer la photo pour ",
          change: "Changer la photo",
          keep: "Garder cette photo",
          current: "Photo actuelle",
          stop: "Arrêter la recherche",
          done: "Terminer",
        }
      : {
          search: "Search this batch",
          settings: "Settings",
          entry: "Find missing images (2)",
          save: "Save photo for ",
          change: "Change photo",
          keep: "Keep this photo",
          current: "Current photo",
          stop: "Stop searching",
          done: "Done",
        };
  fs.mkdirSync(output, { recursive: true });
  await page.setViewportSize({ width: 1360, height: 1000 });
  const recipes = [
    {
      id: "recipe-1",
      name: "Spaghetti carbonara",
      time: 25,
      servings: 4,
      ingredients: [
        { name: "Guanciale", qty: 150, unit: "g" },
        { name: "Pecorino", qty: 50, unit: "g" },
      ],
      steps: [
        {
          text: "Cook pasta. Toss with eggs and cheese.",
          images: [
            {
              id: "step-photo",
              url: "/api/recipe-images/candidates/step/preview",
            },
          ],
        },
      ],
    },
    {
      id: "recipe-2",
      name: "Salmon with leeks",
      time: 30,
      servings: 2,
      ingredients: [
        { name: "Salmon", qty: 2, unit: "" },
        { name: "Leeks", qty: 2, unit: "" },
      ],
      steps: [{ text: "Gently cook the leeks and bake the salmon." }],
    },
  ];
  recipes.push({
    ...recipes[1],
    id: "covered-recipe",
    name: "Already covered, steps without photos",
    image: { id: "cover", url: "/api/recipe-images/candidates/cover/preview" },
  });
  let searches = 0,
    saves = 0,
    attempts = 0;
  const errors = [];
  page.on("pageerror", (e) => errors.push(e.message));
  await page.route("**/*", async (route) => {
    const url = new URL(route.request().url());
    const headers = {
      "access-control-allow-origin": "*",
      "access-control-allow-headers": "*",
      "access-control-allow-methods": "*",
    };
    const json = (body) =>
      route.fulfill({
        contentType: "application/json",
        headers,
        body: JSON.stringify(body),
      });
    if (route.request().method() === "OPTIONS")
      return route.fulfill({ headers, status: 204 });
    if (url.pathname === "/auth/session")
      return json({ mode: "Disabled", authenticated: true });
    if (url.pathname === "/api/user-settings") return json({ language });
    if (url.pathname === "/api/recipes") return json(recipes);
    if (url.pathname === "/api/recipe-images/status")
      return json({
        enabled: true,
        monthlyCapMicros: 5000000,
        usedMicros: 0,
        failures: 0,
        period: "2026-10",
      });
    if (url.pathname.endsWith("/image-suggestions")) {
      searches++;
      const id = url.pathname.split("/")[3];
      if (id === "covered-recipe")
        throw new Error("Missing step photos must not trigger search");
      return json({
        candidates: [1, 2, 3].map((number) => ({
            id: "candidate-" + id + "-" + number,
            title: "Published recipe photo " + number,
            sourceUrl:
              "https://www.bbcgoodfood.com/recipes/ultimate-spaghetti-carbonara-recipe",
            previewUrl: "/api/recipe-images/candidates/" + id + "/preview",
          })),
      });
    }
    if (url.pathname.endsWith("/preview"))
      return route.fulfill({
        headers,
        contentType: "image/png",
        body: fs.readFileSync(
          path.resolve(
            __dirname,
            "../composeApp/src/commonMain/composeResources/drawable/recipe_placeholder.png",
          ),
        ),
      });
    if (url.pathname.endsWith("/cover")) {
      attempts++;
      if (attempts === 1)
        return route.fulfill({
          headers,
          status: 502,
          contentType: "application/json",
          body: JSON.stringify({ error: "download_failed" }),
        });
      const r = recipes.find((x) => url.pathname.includes(x.id));
      const input = route.request().postDataJSON();
      if ((input.expectedImageId ?? null) !== (r.image?.id ?? null))
        throw new Error("Save must send the cover ID that is being replaced");
      saves++;
      r.image = {
        id: "saved-" + saves,
        url: "/api/recipe-images/candidates/recipe-1/preview",
      };
      return json(r);
    }
    if (url.pathname.startsWith("/api/")) return json([]);
    return route.continue();
  });
  await page.goto(baseURL + "/#/recipes");
  await page.getByRole("button", { name: /Salmon with leeks/ }).waitFor();
  if (
    await page.getByRole("button", { name: labels.entry, exact: false }).count()
  )
    throw new Error("Image search must not appear on the recipe list");
  await page.getByText(labels.settings, { exact: true }).click({ force: true });
  await page
    .getByRole("button", { name: labels.entry, exact: false })
    .waitFor();
  await page.screenshot({ path: path.join(output, "settings-desktop.png") });
  await page.setViewportSize({ width: 390, height: 844 });
  await page.waitForTimeout(500);
  await page.screenshot({ path: path.join(output, "settings-mobile.png") });
  await page.setViewportSize({ width: 1360, height: 1000 });
  await page.getByText("Mirabelle", { exact: true }).waitFor();
  await page
    .getByRole("button", { name: labels.entry, exact: false })
    .click({ force: true });
  await page.getByRole("button", { name: labels.search, exact: true }).waitFor();
  if (
    await page
      .getByText("Already covered, steps without photos", { exact: true })
      .count()
  )
    throw new Error("Only recipes without main covers belong in review");

  await Promise.all([
    page.waitForResponse((r) =>
      r.url().endsWith("/recipe-2/image-suggestions"),
    ),
    page
      .getByRole("button", { name: labels.search, exact: true })
      .click({ force: true }),
  ]);
  await page
    .getByRole("button", { name: labels.stop, exact: true })
    .click({ force: true });
  // The next queued search starts after 6100 ms.
  await page.waitForTimeout(6300);
  if (searches !== 1) throw new Error("Stop must cancel queued searches");
  await Promise.all([
    page.waitForResponse((r) =>
      r.url().endsWith("/recipe-1/image-suggestions"),
    ),
    page
      .getByRole("button", { name: labels.search, exact: true })
      .click({ force: true }),
  ]);
  await page.getByRole("button", { name: labels.stop, exact: true }).waitFor({ state: "hidden" });
  if (searches !== 2 || saves !== 0)
    throw new Error("Search must not save images");
  await page.screenshot({ path: path.join(output, "desktop.png") });
  const photo = (number) => page.getByRole("button", {
    name: labels.save + "Salmon with leeks" + (language === "fr" ? " : " : ": ") + "Published recipe photo " + number,
    exact: true,
  });
  const savePhoto = async (number) => {
    await Promise.all([
      page.waitForResponse((r) => r.url().endsWith("/cover")),
      photo(number).click({ force: true }),
    ]);
    await page.waitForTimeout(300);
  };
  await savePhoto(1);
  if (saves !== 0 || searches !== 2) throw new Error("Failed save must retain choices without another search");
  await savePhoto(1);
  const change = () => page.getByRole("button", { name: labels.change, exact: true }).first();
  await change().waitFor();
  if (saves !== 1) throw new Error("Photo click must save immediately");
  await page.screenshot({ path: path.join(output, "saved.png") });
  await change().click({ force: true });
  await page.getByRole("button", { name: labels.keep, exact: true }).waitFor();
  if (searches !== 2 || saves !== 1) throw new Error("Changing must reopen existing choices without requests");
  await photo(1).click({ force: true });
  await page.waitForTimeout(200);
  if (attempts !== 2) throw new Error("Current photo must not save again");
  await page.setViewportSize({ width: 390, height: 844 });
  await page.waitForTimeout(500);
  await page.screenshot({ path: path.join(output, "mobile.png") });
  await page.setViewportSize({ width: 1360, height: 1000 });
  await page.waitForTimeout(500);
  await savePhoto(2);
  if (saves !== 2 || searches !== 2) throw new Error("Replacement must save without re-searching");
  await change().waitFor();
  await change().click({ force: true });
  await page.getByRole("button", { name: labels.keep, exact: true }).click({ force: true });
  await change().waitFor();
  if (saves !== 2) throw new Error("Keep this photo must not issue a save");
  await page.screenshot({ path: path.join(output, "changed.png") });
  await page
    .getByRole("button", { name: labels.done, exact: true })
    .click({ force: true });
  await page.waitForURL("**/#/settings");
  if (errors.length) throw new Error(errors.join("\n"));
  console.log(
    "Verified cancellation, immediate saving, retry, change/keep, conditional replacement and responsive retention.",
    { language, searches, saves, attempts },
  );

}

module.exports = { checkRecipeImages };

async function main() {
  const { chromium } = require(process.env.MIRABELLE_PLAYWRIGHT_MODULE || "playwright");
  const browser = await chromium.launch({
    headless: true,
    executablePath: process.env.MIRABELLE_CHROME_PATH,
  });
  try {
    const language = process.env.MIRABELLE_TEST_LANGUAGE || "en";
    const output = path.resolve(__dirname, "../outputs/recipe-images", language);
    const baseURL = process.env.MIRABELLE_TEST_BASE_URL || "http://localhost:8080";
    await checkRecipeImages(await browser.newPage(), language, baseURL, output);
  } finally {
    await browser.close();
  }
}

if (require.main === module) {
  main().catch((error) => {
    console.error(error);
    process.exitCode = 1;
  });
}
