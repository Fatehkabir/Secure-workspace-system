# Keystone — Build & Installation Guide

This guide explains how to package **Keystone** into a standalone Windows application (`Keystone.exe`) or Windows installer (`Keystone-0.1.0.exe`), and what manual steps are required on Teacher and Student PCs.

---

## Part 1: Building the Software Package (Developer Machine)

### Prerequisites
- **Windows 10 / 11 (64-bit)**
- **JDK 25** (already includes `jpackage.exe`)
- **WiX Toolset** *(Optional — only needed if you want a `.exe` / `.msi` setup wizard; not needed for the portable `Keystone.exe` bundle)*:
  - Install WiX v3.11+ (`candle.exe` / `light.exe`) or WiX v4/v5 (`wix.exe`) and ensure it is on your system `PATH` (e.g., `dotnet tool install --global wix` or download from [wixtoolset.org](https://wixtoolset.org/)).

### Build Command
Open PowerShell in the project folder and run:
```powershell
.\build-installer.ps1
```
This produces:
- **Portable App (`target\dist\Keystone\Keystone.exe`)** — Ready to copy/zip to any Windows PC and double-click. **No Java or Maven installation is required** on target PCs because the Java 25 runtime is bundled inside.
- **Windows Setup Installer (`target\dist\Keystone-0.1.0.exe`)** — Generated automatically if WiX Toolset is installed. Adds Start Menu & Desktop shortcuts and supports clean uninstall via Windows **Settings → Apps**.

---

## Part 2: Installing & Running on End-User PCs

### Option A: Using the `.exe` Installer
1. Copy `Keystone-0.1.0.exe` to the Teacher or Student PC.
2. Double-click `Keystone-0.1.0.exe` and follow the installation wizard.
3. Launch **Keystone** from the Desktop shortcut or Windows Start Menu.

### Option B: Using the Portable Bundle
1. Zip the entire `target\dist\Keystone\` folder and copy it to the target PC.
2. Extract the folder (e.g., to `C:\Keystone\`).
3. Double-click `Keystone.exe` inside that folder to launch.

---

## Part 3: Manual Setup Requirements (Per Role)

### 1. Single-PC / Local Testing Mode
- **Zero extra setup required.** Launch `Keystone.exe` directly; it uses the built-in H2 database automatically.

### 2. Multi-PC LAN Exam Mode (Teacher PC Setup)
If multiple student PCs will connect to a Teacher PC over a local network:
1. **Install PostgreSQL** on the Teacher PC (PostgreSQL 14+ recommended).
2. **Create a database** (e.g., `examworkspace`) and a database user with password.
3. **Configure PostgreSQL for LAN connections**:
   - In `postgresql.conf`: set `listen_addresses = '*'`
   - In `pg_hba.conf`: allow your LAN subnet (e.g., `host all all 192.168.0.0/16 scram-sha-256`) and restart the PostgreSQL service.
4. **Allow Windows Firewall Ports** on the Teacher PC (Inbound Rules):
   - **TCP `5432`** — PostgreSQL database connections
   - **UDP `54320`** — Automatic LAN server discovery beacon
   - **TCP `8766`** — Live teacher screen sharing stream
5. Open **Keystone** → click **Server Config** → enter your PostgreSQL host/port/database/credentials.

### 3. Student PC Setup
1. Install or extract **Keystone** on each Student PC.
2. **Supported Browser (for Allowed Websites)**: Install **Google Chrome** or **Microsoft Edge** so the secured Incognito / InPrivate exam browser can launch.
3. **Built-in Code IDE Compilers (Optional)**:
   If your exam uses the built-in Code IDE, install the required language toolchains on Student PCs and ensure they are on `PATH`:
   - **Java**: JDK (`javac` / `java`)
   - **Python**: Python 3 (`python` or `py`)
   - **C / C++**: MinGW-w64 / GCC (`gcc`, `g++`)
   - **JavaScript**: Node.js (`node`)
4. **LAN Connection**: Ensure Student PCs are on the same Wi-Fi/LAN as the Teacher PC, open **Keystone**, and use **Server Config** to auto-discover or connect to the Teacher PC.

### 4. Teacher Google Sign-In (Optional)
- If teachers want to use **Sign in with Google**, place your Google Cloud Desktop OAuth client ID in `google-oauth.properties` or configure it inside **Connect Google Account** on first launch.
