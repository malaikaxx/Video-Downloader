# StreamVault Enterprise — Media Operations Portal (v2.0)

A full-stack **Spring Boot 3.3.5 + Java 21 + Microsoft SQL Server** enterprise video acquisition and media management portal powered by `yt-dlp`.

## Key Features Added in v2.0

### Workspace Modules
- **Media Studio**: Real-time URL analyzer with auto platform detection, rich video preview (thumbnail, uploader, views, upload date, description), real stream format extraction (4K, 2K, 1080p, 720p, 480p, 360p, M4A, MP3, WAV, Subtitles), FFmpeg clip-range trimming, metadata embedding, thumbnail downloader, and one-click bookmarking.
- **Batch Downloader & Live Queue**: Concurrent 4-worker Java thread pool (`DownloadJobManager`) supporting up to 25 URLs per batch with live progress bars, transfer speed, ETA, cancel, and save-to-disk actions.
- **Playlist & Channel Studio**: Inspect up to 50 items from supported playlist URLs with checkboxes, select-all, and bulk queue launching.
- **Saved Library & Collections**: Persistent SQL Server bookmarks (`saved_media` table) with collections (`Watch Later`, `Favorites`, `Tutorials`, `Music`, `Research`), tags, notes, and instant search/filter.

### Insights & Operations
- **Download History & Audit Logs**: Searchable, filterable (by platform and media type), deletable history table with **UTF-8 CSV Export**.
- **Analytics & Insights**: Live KPI cards and interactive **Chart.js** visualizations (7-Day Download Trend, Platform Breakdown Doughnut, Media Type Distribution).
- **Developer REST API Portal**: Built-in API reference documenting every endpoint with a live `/api/system/status` health tester.
- **Support Center**: Integrated ticket submission and tracking (`OPEN`, `IN_PROGRESS`, `RESOLVED`) persisted in SQL Server with unique `SV-XXXXXX` references.
- **System Health Console**: Live telemetry for `yt-dlp` version, FFmpeg detection, JVM heap usage gauge, active threads, uptime, and database record counts.
- **Profile & Settings**: Update display name, email, phone, birthdate, default quality preset, **Dark/Light Enterprise theme toggle**, and BCrypt password change with live strength meter.
- **Command Palette (`Ctrl+K`)**: Quick keyboard launcher for instant navigation and actions across the portal.

## Running the Project
1. Ensure **Microsoft SQL Server** is running on `localhost:1433` with database `StreamVaultDB`.
2. Open `C:\Users\ADMIN\Desktop\streamvault-video-downloader` in **IntelliJ IDEA** (or run `.\mvnw.cmd spring-boot:run`).
3. Navigate to `http://localhost:8080`.
4. Optional: Install **FFmpeg** and add it to your Windows `PATH` to unlock 4K/1440p video+audio merging, MP3/WAV audio transcoding, clip-range trimming, and ID3/MP4 metadata embedding.

## Public Cloud Deployment (24/7 Public Website)
This project includes a `Dockerfile`, `application-prod.properties`, and `render.yaml` so you can deploy it publicly on **Render**, **Railway**, or any Docker host with `yt-dlp` and `FFmpeg` pre-installed.

### Deploy on Render (Free Public Link)
1. Push the latest changes to GitHub (`origin`: `malaikaxx/Video-Downloader`).
2. Sign in to the **Render Dashboard** with GitHub.
3. Click **New + → Blueprint** (or **Web Service**), select the `malaikaxx/Video-Downloader` repository, and deploy. Render automatically detects `render.yaml` and builds using the `Dockerfile`.
4. Once live, Render gives you a permanent public HTTPS URL.

> **Note on Persistence:** By default, the `prod` profile uses an embedded **H2** file database (`DATA_DIR=/app/data`) so deployment requires zero external database setup. On Render's free tier, the filesystem resets on redeploy/restart. To persist user accounts, history, and saved media permanently across redeploys, create a free **PostgreSQL** database (e.g., on Render, Neon, or Supabase) and set these environment variables in your host dashboard:
> - `DB_URL=jdbc:postgresql://<host>:<port>/<db>`
> - `DB_USERNAME=<user>`
> - `DB_PASSWORD=<password>`
> - `DB_DRIVER=org.postgresql.Driver`
> - `JPA_DIALECT=org.hibernate.dialect.PostgreSQLDialect`
