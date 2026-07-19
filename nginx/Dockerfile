# ===================================================================
# BananaBillPro — Production Nginx with SSL
# ===================================================================
# Multi-stage: Build frontend → Serve via Nginx with HTTPS
# ===================================================================

# --- Stage 1: Build Frontend ---
FROM node:20-alpine AS frontend-builder

WORKDIR /app

# Install dependencies first (cache layer)
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci --silent

# Copy source and build
COPY frontend/ .
RUN npm run build

# --- Stage 2: Production Nginx ---
FROM nginx:1.27-alpine

# Remove default config
RUN rm -f /etc/nginx/conf.d/default.conf

# Copy custom Nginx config
COPY nginx/nginx.conf /etc/nginx/templates/default.conf.template

# Copy built frontend
COPY --from=frontend-builder /app/dist /usr/share/nginx/html

# Create directories for certbot
RUN mkdir -p /var/www/certbot
RUN mkdir -p /etc/letsencrypt

# Expose both HTTP and HTTPS
EXPOSE 80 443

# Nginx uses envsubst for $DOMAIN variable replacement
# The nginx:alpine image handles this automatically via templates
CMD ["nginx", "-g", "daemon off;"]
