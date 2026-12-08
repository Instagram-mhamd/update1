# UltimateSMPCore — DEV ABDULRAHMAN

Comprehensive PaperMC 1.20.1 / 1.21.1 SMP Core Plugin (Java 21 + Maven).

## Build Instructions

### Option 1: GitHub Actions (Automatic JAR + ZIP)
1. Upload this entire project folder (including `.github/workflows/build.yml`) to a GitHub repository.
2. Open the **Actions** tab on GitHub and run **Build PaperMC Plugin (Java 21)**.
3. Download the **UltimateSMPCore-Release** artifact containing the compiled `.jar` and `.zip`.

### Option 2: Local Maven Build
```bash
mvn -B clean package
```
The compiled JAR will be output in `target/UltimateSMPCore-1.0.0.jar`.
