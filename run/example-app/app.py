from prometheus_client import start_http_server, Counter, Gauge
from prometheus_client import make_wsgi_app
from random import random
from wsgiref.simple_server import make_server, WSGIRequestHandler
import threading
import time

# Exemplo simples que incrementa contadores para requests totais e erros
requests_total = Counter('checkout_requests_total', 'Total checkout requests')
requests_errors = Counter('checkout_requests_errors_total', 'Checkout requests errors')

ERROR_RATE = 0.02  # 2% de erros por padrão


def handle_request(error_rate=ERROR_RATE):
    requests_total.inc()
    if random() < error_rate:
        requests_errors.inc()


class QuietHandler(WSGIRequestHandler):
    def log_message(self, *args):
        pass  # suprime logs de acesso HTTP


def checkout_app(environ, start_response):
    """Endpoint /checkout — incrementa contadores para testes de carga."""
    path = environ.get('PATH_INFO', '/')
    if path == '/checkout':
        # ?n=100&error_rate=0.10  ← opcional
        n = 1
        rate = ERROR_RATE
        for part in environ.get('QUERY_STRING', '').split('&'):
            if part.startswith('n='):
                n = max(1, int(part[2:]))
            elif part.startswith('error_rate='):
                rate = float(part[11:])
        for _ in range(n):
            handle_request(rate)
        body = f'ok n={n} error_rate={rate}\n'.encode()
        start_response('200 OK', [('Content-Type', 'text/plain'), ('Content-Length', str(len(body)))])
        return [body]
    # fallback 404
    start_response('404 Not Found', [('Content-Type', 'text/plain')])
    return [b'not found\n']


if __name__ == '__main__':
    # Porta 8000 → /metrics  (prometheus_client built-in)
    start_http_server(8000)
    print('Metrics server listening on :8000/metrics')

    # Porta 8080 → /checkout  (geração de tráfego)
    server = make_server('0.0.0.0', 8080, checkout_app, handler_class=QuietHandler)
    threading.Thread(target=server.serve_forever, daemon=True).start()
    print('Checkout server listening on :8080/checkout')

    while True:
        handle_request()
        time.sleep(1)
