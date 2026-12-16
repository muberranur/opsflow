# ---- Build aşaması ----
FROM node:22-alpine AS build
WORKDIR /app

# Bağımlılıklar ayrı katmanda: kaynak kod değişince tekrar indirilmesin
COPY package.json package-lock.json ./
RUN npm ci --no-audit --no-fund

COPY . .
# Grafana adresi derleme anında gömülür (tarayıcı Grafana'ya doğrudan bağlanır)
ARG VITE_GRAFANA_URL=http://localhost:3000
ENV VITE_GRAFANA_URL=${VITE_GRAFANA_URL}
RUN npm run build

# ---- Çalıştırma aşaması: statik dosyalar + /api yönlendirmesi ----
FROM nginx:1.27-alpine

# nginx resmi imajı /etc/nginx/templates altındaki şablonlara ortam değişkenlerini işler
ENV BACKEND_URL=http://backend:8080
COPY nginx/default.conf.template /etc/nginx/templates/default.conf.template
COPY --from=build /app/dist /usr/share/nginx/html

EXPOSE 80
HEALTHCHECK --interval=30s --timeout=3s CMD wget -q -O /dev/null http://127.0.0.1/healthz || exit 1
