# Frontend build + Nginx serve
FROM node:22-alpine AS builder

WORKDIR /app
COPY ecofarm_frontend/package*.json ./
RUN npm ci
COPY ecofarm_frontend/ ./
RUN npm run build

FROM nginx:alpine
COPY --from=builder /app/dist /usr/share/nginx/html
COPY deploy/frontend/nginx.conf /etc/nginx/conf.d/default.conf
EXPOSE 80
CMD ["nginx", "-g", "daemon off;"]