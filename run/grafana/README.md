Grafana provisionado para este ambiente

Como usar:

1. Suba os serviços (no root do repositório):

```
docker-compose -f run/docker-compose.yaml up -d
```

2. Acesse Grafana: http://localhost:3000
   - usuário: `admin`
   - senha: `admin`

3. Acesse Prometheus (query UI): http://localhost:9090

4. Gere tráfego para popular métricas (endpoint /checkout mapeado para a porta 8001):

```
curl 'http://localhost:8001/checkout?n=100'
```

5. Painel provisionado: "Prometheus - Checkout app"
   - Métricas disponíveis usadas no painel: `checkout_requests_total`, `checkout_requests_errors_total`, `up`
