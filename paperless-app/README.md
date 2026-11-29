# Paperless smartphone app (Flutter)

**Status: the code is written (with an AI coding tool) but it was not built or run on a device yet.**
The platform folders (`android/`, `ios/`) do not exist until `flutter create` has been run, see below.
A working smartphone app is the installable web app in `paperless-webui` (see the main README).

A very small Flutter app for the Paperless document management system (Sprint 5).
It uses the same REST API as the web UI:

- log in (`POST /api/sessions`)
- list the documents and their OCR status (`GET /api/documents`)
- full-text search (`GET /api/documents?q=`, press enter in the search field)
- tap a document to see its OCR status and the GenAI summary

## Run it

Needs the [Flutter SDK](https://docs.flutter.dev/get-started/install) and an Android emulator or a phone.

1. Start the system: `docker compose up --build` (in the project root) and register a user in the web UI (http://localhost/).
2. Create the platform folders once (the Dart code is already here):

   ```bash
   cd paperless-app
   flutter create --project-name paperless_app .
   ```

3. Allow plain HTTP for the local server. In `android/app/src/main/AndroidManifest.xml` add the permission above `<application ...>`
   and the attribute to the `<application>` tag:

   ```xml
   <uses-permission android:name="android.permission.INTERNET"/>
   <application android:usesCleartextTraffic="true" ...>
   ```

4. Start the emulator (or connect a phone) and run:

   ```bash
   flutter pub get
   flutter run
   ```

5. Log in. The server field is `http://10.0.2.2:8080` for the Android emulator (that is the computer running Docker).
   On a real phone use the IP address of your computer in the same Wi-Fi, e.g. `http://192.168.0.10:8080`.

Test: `flutter test`
