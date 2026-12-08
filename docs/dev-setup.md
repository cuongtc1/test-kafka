# Dev environment setup

## Software (verified on the dev machine on 2026-12-08)

| Software | Version |
|---|---|
| JDK | Temurin 25 (LTS), `JAVA_HOME` points to it |
| Node.js / npm | 26 / 11 |
| Git | 2.56 |
| Docker Desktop | 29.10 (WSL2 backend), Compose v5 |
| IntelliJ IDEA | 2026.3: run and debug the Java services |
| VS Code | Browse the whole project, frontend work |

Maven does **not** need to be installed: use `./mvnw` from the repo.

## Docker resource limits

Docker Desktop runs on WSL2, so its Settings have **no RAM slider**. The limit is set in
`%USERPROFILE%\.wslconfig`:

```ini
[wsl2]
memory=6GB
processors=4
swap=2GB
```

After editing this file: quit Docker Desktop completely, run `wsl --shutdown`, wait a few seconds, then start Docker again.
Check with `docker info`: `Total Memory` should be about 5.8 GiB.

## IntelliJ IDEA

- **Settings → Editor → Code Style**: tick *Enable EditorConfig support* (on by default), so tab indentation comes from `.editorconfig`.
- **Settings → Editor → File Encodings**: set *Default encoding for properties files* to **UTF-8**.
- Run configuration of each service: VM options `-Xmx256m`.

## VS Code

Open the repo root. VS Code will suggest the extensions listed in `.vscode/extensions.json`.
The **EditorConfig** extension is required, because VS Code does not read `.editorconfig` on its own.
