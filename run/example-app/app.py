from prometheus_client import start_http_server, Counter, Gauge
from random import random
import time

# Exemplo simples que incrementa contadores para requests totais e erros
requests_total = Counter('checkout_requests_total', 'Total checkout requests')
requests_errors = Counter('checkout_requests_errors_total', 'Checkout requests errors')


def handle_request():
    requests_total.inc()
    # simula erro ~2% das requisições
    if random() < 0.02:
        requests_errors.inc()


if __name__ == '__main__':
    # expõe métricas em /metrics na porta 8000
    start_http_server(8000)
    print('Example app listening on :8000 (metrics)')
    while True:
        handle_request()
        time.sleep(1)
