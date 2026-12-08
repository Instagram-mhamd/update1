# UltimateSMPCore — DEV ABDULRAHMAN

Comprehensive PaperMC 1.20.x / 1.21.1 SMP Core Plugin (Java 21 + Maven).

## Build Instructions

### Option 1: GitHub Actions (Automatic JAR)
1. Upload this entire repository (including `.github/workflows/build.yml`) to GitHub.
2. Open the **Actions** tab and run **Build PaperMC Plugin (Java 21)**.
3. Download **UltimateSMPCore-Release** containing `UltimateSMPCore-1.0.0.jar`.

### Option 2: Local Maven Build
```bash
mvn -B clean package
```
Output JAR: `target/UltimateSMPCore-1.0.0.jar`.
