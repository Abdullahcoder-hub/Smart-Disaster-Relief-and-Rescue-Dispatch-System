# Smart Disaster Response System (SDRS)

A Core Java OOP & Java Swing Command Center application for coordinating multi-source disaster alerts, 4-layer verification, rescue fleet dispatch, hospital/shelter routing, inventory logistics, offline SMS synchronization, and atomic file persistence.

## Features

- **Modern Java Swing Command Center (`com.sdrs.ui`)**:
  - Collapsible dark-navy `Sidebar` organized into 5 sections (*Overview*, *Disaster Management*, *Rescue Operations*, *Resources*, *System*) across 15 dedicated panels.
  - Top `HeaderPanel` with live clock, global search, notification indicator, admin profile, theme toggle, save, and logout controls.
  - Real-time `DashboardPanel` featuring 8 live KPI `StatCard`s, 6 custom Java2D `ChartPanel`s (disaster types, alert verification, casualty statistics, fleet availability, hospital occupancy, shelter occupancy), Critical Alerts table, and Recent Activity feed.
  - Citizen portal lets reporters choose Citizen or Officer; citizens provide a phone number, while officers provide an officer ID and authorization token. Direct reports and citizen offline-SMS reports are supported. Admins can manually verify selected citizen or offline-SMS reports.
  - Fleet, hospital, shelter, and inventory panels support resource add/remove or stock increase/decrease controls with data persistence. Admins can set each inventory item's maximum capacity and minimum alert level; capacity decreases clamp available stock to the new maximum. Shelter releases validate against current occupancy; invalid over-releases are rejected.
  - No default zones are preloaded; saved user-entered incidents remain in `data/zone_telemetry.txt`.
  - Incoming incident reports appear in the admin notification bell with dispatch / do-not-dispatch choices. Multiple citizen reports for the same area are grouped into one notification and one rescue-team dispatch; the shared incident zone contains the combined current casualty information. Held missions state the exact resource or capacity needed in plain English and automatically resume when it becomes available; insufficient hospital beds or shelter spaces raise capacity errors before supplies are added.
  - Consistent dark-only Navy interface throughout the citizen portal and command center; input controls keep dark surfaces while focused.
  - Non-blocking `SwingWorker` execution for dispatch, data persistence, and report export.
- **Normalized Priority Scoring & Leaderboard**: `DisasterZone` implements `Prioritizable` using weighted trapped, critical injury, damage, and waiting time scores, managed via `PriorityQueue<DisasterZone>`.
- **Multi-Source Alert Pipeline**: `TelemetryAlert`, `OfflineSMSAlert`, `CitizenSOSAlert`, and `OfficerAlert` flow through `VerificationEngine` with full persistence of citizen messages, sensor readings, timestamps, and verification notes.
- **Offline SMS Buffer**: Accepts legacy `SOS#ZONE#TYPE#TRAPPED:n#INJURED:n#USER:phone` and extended packets with critical injuries/details; deduplicates, persists queue & seen keys, and synchronizes in batches.
- **4-Layer Verification Engine**: Telemetry cross-check, persisted crowd consensus (3+ unique reporters), dynamic reporter trust scoring (auto-blacklist `< 0.25`), and `ReconDroneUnit` thermal inspection.
- **Polymorphic Rescue Fleet**: `BoatRescueUnit`, `CardiacMedicalUnit`, `AerialHelicopterUnit`, `HeavySearchAndRescueUnit`, `ReliefSupplyTruck`, and `ReconDroneUnit` with terrain, weather, fuel + safety reserve, and maintenance checks.
- **Atomic Shuttle Dispatch & Rollback**: `DispatchCenter` manages Mission & Unit lifecycles, multi-trip shuttles, exact remaining-mission restock plans, separate trapped-person and injured-patient accounting, hospital bed routing (`ICU`, `TRAUMA`, `GENERAL`), spillover shelter allocation, and full resource rollback (hospital beds, shelter capacity, inventory supplies, unit availability) on failure.
- **Security**: `AdminAuthService` reads `.env` / OS environment credentials, performs constant-time comparison, enforces temporary lockout after 5 failed attempts, masks reporter PII in logs/audit exports, and sanitizes user inputs.

## Project Structure

```
backend/src/com/sdrs/
├── SDRSApplication.java
├── enums/
├── interfaces/
├── exceptions/
├── model/
├── fleet/
├── alerts/
├── engine/
├── service/      (HospitalRoutingService, ShelterAllocationService, InventoryService, AdminAuthService)
├── io/           (DataLoader, DataPersistence, AuditReportExporter)
└── util/
frontend/src/com/sdrs/
├── Main.java
└── ui/
    ├── SDRSSwingApp.java
    ├── theme/      (ThemeManager, UIConstants, FontManager)
    ├── components/ (Sidebar, HeaderPanel, StatCard, StatusBadge, ModernButton, ModernTable, SearchField, ProgressCard, ChartPanel, RoundedPanel, VectorIcons)
    └── panels/     (DashboardPanel, ZonesPanel, AlertsPanel, VerificationPanel, ReportersPanel, FleetPanel, DispatchPanel, MissionsPanel, HospitalsPanel, SheltersPanel, InventoryPanel, OfflineSMSPanel, AuditPanel, SettingsPanel)
```

## Compile and Run

```powershell
New-Item -ItemType Directory -Force -Path out | Out-Null
$files = Get-ChildItem -Path frontend\src, backend\src -Recurse -Filter *.java | ForEach-Object { $_.FullName }
javac -d out $files
java -cp out com.sdrs.Main
```

Run `com.sdrs.Main` with the project root as the working directory so it can locate `.env` and `data/`. Operating-system environment variables (`SDRS_ADMIN_USERNAME`, `SDRS_ADMIN_PASSWORD`) take precedence over `.env`.

### Run Automated Test Suite & GUI Smoke Test

```powershell
$all = Get-ChildItem -Path frontend\src, backend\src, test -Recurse -Filter *.java | ForEach-Object { $_.FullName }
javac -d out $all
java -cp out com.sdrs.test.SDRSTestSuite
java -cp out com.sdrs.test.SDRSGuiSmokeTest out\screenshots
```

## OOP Concepts Demonstrated

- **Abstraction**: `RescueUnit`, `AlertSource`, `Prioritizable`, `Trackable`, `Reportable`, `RefreshablePanel`, `UIContext`.
- **Inheritance & Polymorphism**: Dynamic dispatch on `deploy()`, `canOperateInTerrain()`, `canOperateInWeather()`, `processAlert()`, and `RefreshablePanel` modules.
- **Encapsulation**: Validated state transitions in `Mission`, consistent casualty validation in `DisasterZone`, guarded deductions & rollback in `BaseInventory`, and centralized theming in `ThemeManager`.
- **Exception Handling**: 12 domain-specific checked and unchecked exceptions.
