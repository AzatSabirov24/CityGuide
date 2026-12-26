This is a Kotlin Multiplatform project targeting Android, iOS, Web, Desktop (JVM), Server.

* [/app/iosApp](./app/iosApp/iosApp) contains an iOS application. Even if you’re sharing your UI with Compose Multiplatform,
  you need this entry point for your iOS app. This is also where you should add SwiftUI code for your project.

* [/app/shared](./app/shared/src) is for code that will be shared across your Compose Multiplatform applications.
  It contains several subfolders:
  - [commonMain](./app/shared/src/commonMain/kotlin) is for code that’s common for all targets.
  - Other folders are for Kotlin code that will be compiled for only the platform indicated in the folder name.
    For example, if you want to use Apple’s CoreCrypto for the iOS part of your Kotlin app,
    the [iosMain](./app/shared/src/iosMain/kotlin) folder would be the right place for such calls.
    Similarly, if you want to edit the Desktop (JVM) specific part, the [jvmMain](./app/shared/src/jvmMain/kotlin)
    folder is the appropriate location.

* [/app/core/network](./app/core/network/src) — the Ktor HTTP client and the per-platform server address.
* [/app/features](./app/features) — feature modules (`cities`, `places`, `translator`): screen, ViewModel, repository
  and a Navigation 3 entry. Features don't depend on each other; `:app:shared` wires them together
  in `NavDisplay`.
* [/build-logic](./build-logic) — convention plugins (`cityguide.kmp.library`, `cityguide.kmp.compose`,
  `cityguide.feature`) with the shared setup of all KMP modules.
* [/core](./core/src) — models and the API contract shared by the client and the server.
  The most important subfolder is [commonMain](./core/src/commonMain/kotlin). If preferred, you
  can add code to the platform-specific folders here too.

* [/server](./server/src/main/kotlin) is for the Ktor server application.

### Local backend

Step-by-step guide with troubleshooting (in Russian): [server/README.md](./server/README.md).
Deploying the backend to a Hetzner server (in Russian): [deploy/README.md](./deploy/README.md).
Release builds of the apps use `SERVER_URL` from `local.properties` when it is set; debug builds always use the local server.

The server needs PostgreSQL + PostGIS, which runs in Docker:

```shell
routing/build.sh                # once: download the Almaty road map and prepare walking routes
docker compose up -d            # start the database and the walking router
./gradlew :server:importOsm     # import places of all cities (re-run to sync)
./gradlew :server:run           # start the API on http://localhost:8080
```

Database settings come from environment variables `DB_URL`, `DB_USER`, `DB_PASSWORD`
(defaults match `docker-compose.yml`). Cities live in the `cities` table: three come from the
migrations, users add others in the app (`POST /cities/{osmId}`);
`IMPORT_CITY=bangkok ./gradlew :server:importOsm` imports a single city.
Places come from OpenStreetMap and are completed from [Overture Maps](https://overturemaps.org) and [Foursquare Open Source Places](https://opensource.foursquare.com/os-places/). Foursquare needs a free Hugging Face token (`HF_TOKEN`, or `~/.cache/huggingface/token` locally) and accepted terms on the dataset page; without it the import skips Foursquare.
Walking routes come from our own [Valhalla](https://github.com/valhalla/valhalla) (`routing/`), which follows
sidewalks, crossings and footpaths. Re-run `routing/build.sh` to refresh the map. Outside Almaty or without it the
server asks the public FOSSGIS Valhalla; car routes come from the public OSRM.

Ratings, photos and reviews are shown by the Google Places UI Kit card. It needs `GOOGLE_PLACES_KEY` in
`local.properties`; without the key the apps show only our own data. The website needs its own
`GOOGLE_WEB_KEY`: visitors can see it, so restrict it to the site address, Maps JavaScript API and Places UI Kit.

The translator uses Google Cloud Translation through our server and needs `GOOGLE_TRANSLATE_KEY` in `local.properties`.

Server tests use Testcontainers, so Docker must be running.

### Running the apps

Use the run configurations provided by the run widget in your IDE's toolbar. You can also use these commands and options:

- Android app: `./gradlew :app:androidApp:assembleDebug`
- Wear OS app: `./gradlew :app:wearApp:assembleDebug` (search and walking navigation only)
- Desktop app:
  - Hot reload: `./gradlew :app:desktopApp:hotRun --auto`
  - Standard run: `./gradlew :app:desktopApp:run`
- Server: `./gradlew :server:run`
- Web app:
  - Wasm target (faster, modern browsers): `./gradlew :app:webApp:wasmJsBrowserDevelopmentRun`
  - JS target (slower, supports older browsers): `./gradlew :app:webApp:jsBrowserDevelopmentRun`
- iOS app: open the [/app/iosApp](./app/iosApp) directory in Xcode and run it from there.

### Running tests

Use the run button in your IDE's editor gutter, or run tests using Gradle tasks:

- Android tests: `./gradlew :app:shared:testAndroidHostTest`
- Desktop tests: `./gradlew :app:shared:jvmTest`
- Server tests: `./gradlew :server:test`
- Web tests:
  - Wasm target: `./gradlew :app:shared:wasmJsTest`
  - JS target: `./gradlew :app:shared:jsTest`
- iOS tests: `./gradlew :app:shared:iosSimulatorArm64Test`

---

Learn more about [Kotlin Multiplatform](https://www.jetbrains.com/help/kotlin-multiplatform-dev/get-started.html),
[Compose Multiplatform](https://kotlinlang.org/compose-multiplatform/),
[Kotlin/Wasm](https://kotl.in/wasm/)…

We would appreciate your feedback on Compose/Web and Kotlin/Wasm in the public Slack channel [#compose-web](https://slack-chats.kotlinlang.org/c/compose-web).
If you face any issues, please report them on [YouTrack](https://youtrack.jetbrains.com/newIssue?project=CMP).
