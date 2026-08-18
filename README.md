# ArcadeCheck

ArcadeCheck is a high-performance, native Android application designed to audit arcade ROM collections directly on local device storage. Specifically optimized for landscape-oriented Android gaming handhelds like the Ayn Thor, it allows users to verify their FBNeo/MAME ROM sets against official `.dat` files.

## Key Features

- **High-Speed ZIP Hashing:** Reads the Central Directory header of ZIP archives to extract `CRC32` hashes without full decompression, ensuring lightning-fast scans even for thousands of files.
- **Automatic DAT Management:** Downloads and caches official ClrMamePro/Logiqx `.dat` files directly from GitHub.
- **Smart Auditing:** Categorizes ROMs into Valid, Bad Dump, and Missing.
- **Batch Archiving:** Automatically move non-matching ("Bad") ROMs to an `_archive` subfolder to clean up your active set.
- **Optimized UI:** A modern, minimal Jetpack Compose UI designed for 16:9 landscape handheld displays.
- **Storage Access:** Utilizes `MANAGE_EXTERNAL_STORAGE` permission for direct filesystem I/O, bypassing Scoped Storage bottlenecks.

## Screenshots

*(Add screenshots here)*

## How to Use

1. **Install:** Deploy the APK to your Android device.
2. **Permissions:** Grant the "All Files Access" permission when prompted.
3. **Setup DAT:** Enter a DAT source URL (defaults to FBNeo Arcade) and tap **Download**.
4. **Select ROMs:** Use the built-in Folder Picker to select your ROM directory.
5. **Audit:** Tap **Start Audit** to begin the scan.
6. **Clean Up:** Use the **Archive Bad** button to move non-working ROMs out of your main folder.

## Tech Stack

- **Language:** Kotlin
- **UI:** Jetpack Compose with Material 3
- **Architecture:** MVVM (Model-View-ViewModel)
- **Concurrency:** Kotlin Coroutines
- **I/O:** RandomAccessFile (ZIP Parsing), XmlPullParser (DAT Parsing)

## Development

To build the project locally:

1. Clone the repository.
2. Open in Android Studio (Koala or newer recommended).
3. Build and Run on a connected device or emulator.

## License

*(Add your preferred license here, e.g., MIT)*
