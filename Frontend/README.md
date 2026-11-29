# Nexora Frontend — JavaFX desktop scaffold

Location on the user's Windows laptop: `D:\3rd semester\dsa\Nexora\Frontend`.

## Requirements
- JDK 21+ (the starter is compiled for Java 21; JDK 25 is already installed locally)
- Maven Wrapper included; no global Maven installation required
- Internet access for Maven to download JavaFX dependencies the first time

## Run in VS Code integrated PowerShell terminal
```powershell
Set-Location "D:\3rd semester\dsa\Nexora\Frontend"
.\mvnw.cmd javafx:run
```

## What is implemented
- JavaFX application boot and warm ivory/sage design system
- Login / register **UI previews only** (no authentication calls or password storage)
- Student sidebar + empty dashboard and module placeholders (**preview only**, not real student data)
- Asynchronous backend health-check button using Java's HttpClient; Spring Boot must be running for it to say online
- Maven Wrapper and `config.properties` with API base URL

## Next work
1. Add reusable DTOs and API client.
2. Build reference-data and authentication endpoints in Spring Boot.
3. Wire registration, email verification, login, and in-memory JWT session in the frontend.
4. Replace dashboard placeholders with real API data.
5. Complete features module by module and add FXML screens per Blueprint.

## Important
This is **not** a completed frontend. The login button cannot authenticate yet. It intentionally does not send credentials or store data. There is no mock student account and no fabricated GPA/attendance values.
