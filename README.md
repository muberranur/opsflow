# OpsFlow

**An operations and reliability platform for small engineering teams.** It covers service health monitoring, alerting, incident response, post-mortems, SLO / error-budget tracking and backup verification in one web panel, on top of a full Prometheus + Grafana + Loki observability stack.

[![backend](https://github.com/muberranur/opsflow/actions/workflows/backend.yml/badge.svg)](https://github.com/muberranur/opsflow/actions/workflows/backend.yml)
[![frontend](https://github.com/muberranur/opsflow/actions/workflows/frontend.yml/badge.svg)](https://github.com/muberranur/opsflow/actions/workflows/frontend.yml)
![Java 21](https://img.shields.io/badge/Java-21-orange)
![Spring Boot 4](https://img.shields.io/badge/Spring%20Boot-4-6DB33F)
![React 19](https://img.shields.io/badge/React-19-61DAFB)
![PostgreSQL 17](https://img.shields.io/badge/PostgreSQL-17-4169E1)

> **▶ Live demo: [opsflow-muberranur.vercel.app](https://opsflow-muberranur.vercel.app)**. Click **"Demo hesabıyla gir"** (sign in with the demo account), no registration needed.
> The demo runs on a free server that sleeps when idle, so the first load can take about a minute.
> The interface is in Turkish.

🇹🇷 [Türkçe özet](README.tr.md)

---

## What it does

| Area | What you can do |
|---|---|
| **Service inventory and health checks** | Register services with a health URL. OpsFlow probes them every 30 s and classifies each one as `HEALTHY`, `DEGRADED` (slow) or `DOWN`. |
| **Alerts** | Alerts come from two sources: built-in health rules (e.g. 2 consecutive failures → critical) and Prometheus/Alertmanager via webhook. Duplicates are merged by fingerprint and alerts resolve automatically when the service recovers. |
| **Incident management** | Open an incident from an alert or by hand, assign an owner, and move it through `OPEN → ACKNOWLEDGED → IN_PROGRESS → RESOLVED → CLOSED`. Every change lands on an immutable timeline. |
| **Post-mortems** | Blameless RCA for resolved incidents: impact, root cause, resolution, lessons learned and tracked action items. |
| **SLOs and error budgets** | Availability and latency SLOs per service, with remaining error budget and status `MET` / `AT_RISK` / `BREACHED`. |
| **Backups and restore drills** | Scheduled `pg_dump` with retention, plus an automated restore test into a throw-away database. A Prometheus alert fires if no successful backup is seen for 26 h. |
| **Metrics and logs** | Grafana dashboards (Prometheus metrics, Loki logs) embedded in the panel. |
| **Access control and audit** | JWT authentication, `ADMIN` / `OPERATOR` / `VIEWER` roles enforced server-side, and an audit log of every critical action. |

## Architecture

```mermaid
flowchart LR
    UI["React panel<br/>(MUI, TanStack Query)"] -- "REST + JWT" --> API["OpsFlow API<br/>Spring Boot 4"]
    API --> DB[(PostgreSQL<br/>Flyway)]
    API -- "probes every 30 s" --> SVC["Monitored services"]
    API -- "/actuator/prometheus" --> PROM[Prometheus]
    NODE[node-exporter] --> PROM
    PROM -- "alert rules" --> AM[Alertmanager]
    AM -- "webhook" --> API
    LOGS["Container logs<br/>(JSON / ECS)"] --> ALLOY[Alloy] --> LOKI[Loki]
    PROM --> GRAF[Grafana]
    LOKI --> GRAF
    GRAF -. "embedded panels" .-> UI
    BACKUP["Backup job<br/>pg_dump + restore test"] --> DB
    BACKUP -- "reports result" --> API
```

Each tool has one job: **Prometheus** stores metrics, **Loki** stores logs and **Grafana** visualises them. **OpsFlow** is the workflow and record-keeping layer on top: who did what, and when. Time-series data is never copied into the OpsFlow database.

## Engineering highlights

- **Layered Spring Boot backend:** controllers, services, JPA repositories and DTOs with Bean Validation. The schema changes only through **Flyway migrations**, and Hibernate only validates it.
- **Security:** stateless JWT (HS256) and BCrypt password hashes. Role rules live in one `SecurityFilterChain`, and new endpoints are locked down by default. Login is protected against timing attacks, and machine-to-machine integrations use a separate token.
- **79 backend tests** (JUnit, MockMvc, H2 running the real migrations) and **22 frontend tests** (Vitest, Testing Library).
- **CI/CD (GitHub Actions):** tests, lint and build. The CI also validates the observability config (`promtool`, `amtool`, Loki `-verify-config`, `shellcheck`). Docker images are published to GHCR from `main`.
- **Observability built in:** Micrometer metrics with latency histograms (p95/p99), custom business metrics (`opsflow_alerts_raised_total`, backup freshness), structured JSON logs and pre-provisioned Grafana dashboards.
- **Production-minded details:** UTC everywhere, non-root multi-stage Docker images, an actuator port that is not exposed publicly, health-check history retention, and runbooks for each alert.

## Tech stack

| Layer | Technologies |
|---|---|
| Backend | Java 21, Spring Boot 4, Spring Security (OAuth2 resource server / JWT), Spring Data JPA, Flyway, Micrometer |
| Frontend | React 19, Vite 8, MUI 9 (light/dark theme), React Router 7, TanStack Query, MUI X Charts |
| Data | PostgreSQL 17 |
| Observability | Prometheus, Alertmanager, Grafana, Loki, Grafana Alloy, node-exporter |
| DevOps | Docker, Docker Compose, GitHub Actions, GHCR, Render + Vercel + Neon (live demo) |

## Run it locally

Requires Docker.

```bash
git clone https://github.com/muberranur/opsflow.git
cd opsflow/backend
cp .env.example .env          # set passwords and secrets
docker compose up -d --build
```

| What | URL |
|---|---|
| OpsFlow panel | http://localhost:4000 |
| API | http://localhost:8080 |
| Grafana | http://localhost:3000 |
| Prometheus | http://localhost:9090 |

Sign in with `ADMIN_EMAIL` / `ADMIN_PASSWORD` from `.env`. To start with sample data and the one-click demo login, add `DEMO_MODE=true` to the `backend` service environment.

## Repository layout

```
backend/                 Spring Boot API, Dockerfile, docker-compose.yml
  observability/         Prometheus rules, Alertmanager, Loki, Alloy, Grafana dashboards
  scripts/               backup and restore-test scripts
frontend/                React panel (Vite), nginx config, Dockerfile
docs/DEPLOYMENT.md       free-tier deployment guide (Render + Vercel + Neon)
render.yaml              Render blueprint for the API
.github/workflows/       CI pipelines
```

## Documentation

- [Backend: API reference, alert rules, SLO maths, backups, runbooks](backend/README.md) (Turkish)
- [Frontend](frontend/README.md) (Turkish)
- [Deploying the live demo](docs/DEPLOYMENT.md) (Turkish)

## Scope and limitations

This is a learning and portfolio project. Metrics and SLO targets come from a lab environment. They are not real production data or SLA commitments. The live demo runs without Prometheus, Grafana and Loki, because those don't fit on free hosting, so the Metrics and Logs pages are available only in the local Docker setup. Kubernetes and Terraform are planned as later phases.

## Authors

Built by **Müberra Açık** (backend, observability, DevOps) and **Südem Şanlı** (frontend).
