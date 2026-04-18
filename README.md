# Sentinel SRE — SLI/SLO Evaluation Engine

Motor backend para avaliar SLIs/SLOs definidos via políticas YAML, agregação por serviço, exposição de métricas Prometheus e integração de alertas idempotentes.

Status do projeto
- Implementação da feature `001-sli-slo-evaluation` concluída e verificada (T001–T087).
- Build e testes: `mvn -B verify` (Surefire + Failsafe) — OK.

Principais pontos
- Linguagem: Java 21
- Framework: Quarkus 3.x
- Arquitetura: Clean Architecture (domain ← application ← infrastructure ← api)

Docker Compose de exemplo (app + Prometheus)

Este repositório inclui um exemplo leve para testar a integração com o Sentinel:

- `run/example-app/`: app Python que expõe métricas Prometheus em `:8000/metrics`.
- `run/prometheus/prometheus.yml`: configuração do Prometheus que faz scrape do job `checkout` apontando para o service `example-app`.
- `run/docker-compose.yaml`: compose para subir o `example-app` e o `prometheus`.

Como executar (local)

1. Subir os containers de exemplo:

```bash
cd run
docker-compose up --build -d
```

2. Verificar endpoints:

- App metrics: http://localhost:8000/metrics
- Prometheus UI: http://localhost:9090

3. Configurar o Sentinel para apontar ao Prometheus (no `src/main/resources/application.yaml` ou via config dev):

```yaml
sentinel:
  metric-sources:
    prometheus-local:
      type: prometheus
      baseUrl: http://localhost:9090
      timeoutSeconds: 10
```

4. Rodar o Sentinel em modo dev:

```bash
./mvnw quarkus:dev
```

5. A política de exemplo está em `config/policies/example-checkout-policy.yaml`. Ela calcula a taxa de erro
   usando as métricas `checkout_requests_total` e `checkout_requests_errors_total` expostas pelo app.

Testes & verificação

- Testes unitários rápidos:
```bash
./mvnw test
```
- Verificação completa (unit + integration + jaCoCo):
```bash
./mvnw verify
```

Parar e limpar

```bash
cd run
docker-compose down
```

Notas
- Warnings não bloqueantes podem aparecer em ambiente de testes relativos à configuração de logs (`quarkus.log.console.json*`) e ao exportador OTLP (localhost:4317). Isso não afeta a lógica de avaliação.

Arquivos de interesse
- Políticas (hot-reload): `config/policies/`
- Script de verificação rápido: `scripts/verify-quickstart.sh`
- Runbook operacional: `docs/operations/sentinel-sre-runbook.md`
