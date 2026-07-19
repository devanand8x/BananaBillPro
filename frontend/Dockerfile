# ===================================================================
# BananaBillPro Frontend — Multi-Stage Production Dockerfile
# ===================================================================
# Build: docker build -t bananabill-frontend .
# ===================================================================

# ============ Stage 1: Build ============
FROM node:20-alpine AS build
WORKDIR /app

# Copy package files first (for dependency caching)
COPY package.json package-lock.json ./

# Install dependencies (--legacy-peer-deps handles peer dep conflicts in Docker)
RUN npm install --legacy-peer-deps --silent

# Copy source code
COPY . .

# Build for production
RUN npm run build

# ============ Stage 2: Serve with Nginx ============
FROM nginx:alpine AS runtime

# Remove default nginx config
RUN rm /etc/nginx/conf.d/default.conf

# Copy custom nginx config for SPA
COPY --from=build /app/nginx.conf /etc/nginx/conf.d/default.conf

# Copy built frontend assets
COPY --from=build /app/dist /usr/share/nginx/html

# Security: Run as non-root
RUN chown -R nginx:nginx /usr/share/nginx/html && \
    chown -R nginx:nginx /var/cache/nginx && \
    chown -R nginx:nginx /var/log/nginx && \
    touch /var/run/nginx.pid && \
    chown -R nginx:nginx /var/run/nginx.pid

EXPOSE 80

HEALTHCHECK --interval=30s --timeout=5s --retries=3 \
  CMD curl -f http://localhost:80/ || exit 1

CMD ["nginx", "-g", "daemon off;"]
