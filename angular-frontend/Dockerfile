FROM nginx:1.28-alpine
COPY dist/ebank/browser /usr/share/nginx/html
COPY nginx.conf /etc/nginx/conf.d/default.conf
HEALTHCHECK --interval=10s --timeout=3s CMD wget -q -O - http://127.0.0.1/healthz || exit 1
