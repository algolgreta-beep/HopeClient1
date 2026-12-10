# Сайт Hope: статика (frontend) раздаётся Node-бэкендом (backend). Один сервис.
# Dockerfile нужен, чтобы Railway не детектил gradle-клиент и не пытался собрать Java.
FROM node:20-alpine

WORKDIR /app

# Бэкенд без внешних зависимостей (встроенные http/crypto), npm install не нужен.
COPY package.json ./
COPY backend ./backend
COPY frontend ./frontend

ENV NODE_ENV=production
EXPOSE 8080

CMD ["node", "backend/src/index.js"]
