# Sentinel SRE Runbook

## Endpoint Exposure

Service endpoints exposed by Sentinel SRE:

- `GET /api/v1/health`: global health snapshot (internal operations only).
- `GET /api/v1/health/{serviceName}`: per-service health detail.
- `GET /api/v1/policies`: active policies with version/hash metadata.
- `GET /q/metrics`: Prometheus metrics endpoint.
- `GET /q/health/live` and `GET /q/health/ready`: liveness/readiness probes.

Access controls:

- Apply [run/k8s/network-policy-internal-only.yaml](../../run/k8s/network-policy-internal-only.yaml) to restrict inbound access to internal namespaces.
- Keep API endpoints internal and behind cluster networking controls.

## Safe Rollback Procedure

1. Identify the last known-good policy version from `/api/v1/policies` (`id`, `version`, `configHash`).
2. Restore the policy YAML file in `config/policies/` to the known-good contents.
3. Confirm reload outcome via logs (`Policy reloaded` or `Policy rejected`) and metric `sentinel_policy_reload_total`.
4. Validate system status using `/api/v1/health` and `/q/health/ready`.
5. If rollout remains unstable, revert application artifact to previous release and restart.

## Operational Checks

- Alert flow:
  - `sentinel_alert_dispatched_total`
  - `sentinel_alert_suppressed_total`
- UNKNOWN classification:
  - `sentinel_evaluation_unknown_total{reason=...}`
- Performance:
  - `sentinel_evaluation_duration_seconds`
  - `sentinel_metric_fetch_duration_seconds`

## Incident Notes Template

- Incident start/end:
- Affected policy ID/version:
- SLI(s) impacted:
- UNKNOWN reasons observed:
- Alert dedup/rate-limit behavior:
- Rollback executed (yes/no) and outcome:
