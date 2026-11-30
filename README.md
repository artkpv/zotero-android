# Zotero for Android: attachment folder (Syncthing) fork

An unofficial fork of [Zotero for Android](https://github.com/zotero/zotero-android). It is not affiliated with or endorsed by Zotero or the Corporation for Digital Scholarship.

**What it adds:** an opt-in setting that reads attachment files (PDF, EPUB, …) from a folder on the device. The folder holds a copy of Zotero desktop's `storage/` directory (`<KEY>/<filename>`), kept up to date by Syncthing or any other file-sync tool. Library metadata, collections, notes and **annotations sync with zotero.org exactly as upstream does**. Only file transport moves out of Zotero Storage/WebDAV.

This is useful if:
- your attachments exceed the free Zotero Storage quota and you already sync files yourself, or
- you want to avoid the extra `.zip`/`.prop` copy that WebDAV needs.

## How it behaves

- Settings → **Attachment folder (Syncthing)**: a switch, a folder path or picker, and an "All files access" grant. The status line shows how many `<KEY>` folders it found.
- **The folder is read-only for the app.** It never creates, renames, overwrites or deletes anything there. Downloads, new attachments and "delete file" keep using app-private storage. Zotero annotations live in the database, not in the PDF, so read-only is enough.
- A file found in the folder is opened directly. There's no md5 check and no "changed remotely" prompt; your sync tool owns file freshness.
- A file missing from the folder is **not downloaded**. A toast says it isn't in the folder yet.
- With the switch off, behaviour is identical to upstream.

The branch `syncthing-storage` is upstream `master` plus one small commit (about 15 files, mostly `FileStore`, `AttachmentCreator` and `AttachmentDownloader`, plus a settings screen). It's rebased regularly.

## Setup

1. Share Zotero desktop's storage folder (Zotero settings → Advanced → Files and Folders → Data Directory → `storage/`) with your Android device using Syncthing. Recommended `.stignore`:
   ```
   .zotero-ft-cache
   .zotero-ft-info
   .zotero-reader-state
   ```
   On Android, set the folder type to **Receive Only**.
2. Install the app, log in, and let the library sync.
3. Open Settings → Attachment folder (Syncthing):
   1. Grant all files access.
   2. Pick the synced folder.
   3. Turn on the switch.
4. Restart the app.

You need Android 11 or newer. Tested on a Pixel 10a (Android 17); BOOX testing is in progress.

## Build

You need JDK 17, the Android SDK (compileSdk 37) and Python 3. No PSPDFKit/Nutrient key is needed: PDFs open in the new pdf.js-based reader.

```sh
git clone --recurse-submodules -b syncthing-storage https://github.com/artkpv/zotero-android.git
cd zotero-android
for s in bundle_translators.py bundle_translation.py bundle_pdf-worker.py bundle_citation_proc.py \
         bundle_csl_locales.py bundle_styles.py; do python3 scripts/$s; done
bash scripts/bundle_utilities.sh && bash scripts/bundle_reader.sh && bash scripts/bundle_document-worker.sh
./gradlew --no-configuration-cache :app:assembleDevDebug
adb install -r app/build/outputs/apk/dev/debug/app-dev-debug.apk
```

The app ID is `org.zotero.android.syncthing.debug`, so it installs alongside the official app.

## Licence

AGPLv3, same as upstream (see `COPYING`). The build still includes upstream's legacy Nutrient (PSPDFKit) dependency, which is proprietary and runs unlicensed in this build. That's why no prebuilt APKs are published here. Build it yourself.
