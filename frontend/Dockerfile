# syntax=docker/dockerfile:1
# =====================================================================
# Front Angular : compilé avec Node, puis servi par nginx (quelques Mo, très rapide).
# nginx relaie aussi /api vers l'API Spring Boot : navigateur, front et API partagent
# la même origine, ce qui permet le cookie de session HttpOnly et la protection CSRF.
# =====================================================================

FROM node:22-alpine AS build
WORKDIR /app
COPY package.json package-lock.json ./
RUN npm ci --no-audit --no-fund
COPY . .
RUN npx ng build --configuration production

FROM nginx:1.31-alpine
COPY nginx/default.conf /etc/nginx/conf.d/default.conf
COPY nginx/security-headers.conf /etc/nginx/snippets/security-headers.conf
COPY --from=build /app/dist/frontend/browser /usr/share/nginx/html
EXPOSE 80
HEALTHCHECK --interval=30s --timeout=3s CMD wget -qO /dev/null http://127.0.0.1/ || exit 1
