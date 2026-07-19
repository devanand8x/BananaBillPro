#!/bin/bash
# ===================================================================
# BananaBillPro — SSL Certificate Setup Script (Let's Encrypt)
# ===================================================================
# Usage:
#   chmod +x nginx/init-letsencrypt.sh
#   ./nginx/init-letsencrypt.sh
#
# Prerequisites:
#   - Docker & Docker Compose installed
#   - Domain DNS pointing to this server's IP
#   - Ports 80 and 443 open in firewall
# ===================================================================

set -euo pipefail

# ========== CONFIGURATION (Edit these!) ==========
DOMAIN="${DOMAIN:-bananabill.example.com}"
EMAIL="${SSL_EMAIL:-admin@example.com}"     # Let's Encrypt notifications
STAGING="${SSL_STAGING:-0}"                  # Set to 1 for testing (avoids rate limits)
RSA_KEY_SIZE=4096
DATA_PATH="./nginx/certbot"
COMPOSE_FILE="docker-compose.yml"

# ========== COLOR OUTPUT ==========
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
NC='\033[0m'

log_info()  { echo -e "${GREEN}[INFO]${NC}  $1"; }
log_warn()  { echo -e "${YELLOW}[WARN]${NC}  $1"; }
log_error() { echo -e "${RED}[ERROR]${NC} $1"; }

# ========== PRE-FLIGHT CHECKS ==========
log_info "=========================================="
log_info "  BananaBillPro SSL Setup (Let's Encrypt)"
log_info "=========================================="
echo ""

if ! command -v docker &> /dev/null; then
    log_error "Docker is not installed. Please install Docker first."
    exit 1
fi

if ! command -v docker compose &> /dev/null; then
    log_error "Docker Compose is not installed."
    exit 1
fi

log_info "Domain:  $DOMAIN"
log_info "Email:   $EMAIL"
log_info "Staging: $([ "$STAGING" = "1" ] && echo "YES (test mode)" || echo "NO (production)")"
echo ""

# ========== CHECK IF CERTS ALREADY EXIST ==========
if [ -d "$DATA_PATH/conf/live/$DOMAIN" ]; then
    log_warn "Existing certificates found for $DOMAIN."
    read -p "Do you want to replace them? (y/N) " decision
    if [ "$decision" != "Y" ] && [ "$decision" != "y" ]; then
        log_info "Keeping existing certificates. Exiting."
        exit 0
    fi
fi

# ========== STEP 1: Create required directories ==========
log_info "Step 1/5: Creating directories..."
mkdir -p "$DATA_PATH/conf"
mkdir -p "$DATA_PATH/www"

# ========== STEP 2: Download recommended TLS parameters ==========
if [ ! -e "$DATA_PATH/conf/options-ssl-nginx.conf" ] || [ ! -e "$DATA_PATH/conf/ssl-dhparams.pem" ]; then
    log_info "Step 2/5: Downloading recommended TLS parameters..."
    curl -s https://raw.githubusercontent.com/certbot/certbot/master/certbot-nginx/certbot_nginx/_internal/tls_configs/options-ssl-nginx.conf > "$DATA_PATH/conf/options-ssl-nginx.conf"
    curl -s https://raw.githubusercontent.com/certbot/certbot/master/certbot/certbot/ssl-dhparams.pem > "$DATA_PATH/conf/ssl-dhparams.pem"
else
    log_info "Step 2/5: TLS parameters already exist. Skipping."
fi

# ========== STEP 3: Create dummy certificate (for Nginx to start) ==========
log_info "Step 3/5: Creating dummy certificate for $DOMAIN..."
CERT_PATH="$DATA_PATH/conf/live/$DOMAIN"
mkdir -p "$CERT_PATH"

docker compose -f "$COMPOSE_FILE" run --rm --entrypoint "\
    openssl req -x509 -nodes -newkey rsa:$RSA_KEY_SIZE -days 1 \
    -keyout '/etc/letsencrypt/live/$DOMAIN/privkey.pem' \
    -out '/etc/letsencrypt/live/$DOMAIN/fullchain.pem' \
    -subj '/CN=localhost'" certbot

# Create chain.pem (copy of fullchain for OCSP)
cp "$CERT_PATH/fullchain.pem" "$CERT_PATH/chain.pem" 2>/dev/null || true
log_info "Dummy certificate created."

# ========== STEP 4: Start Nginx with dummy cert ==========
log_info "Step 4/5: Starting Nginx..."
docker compose -f "$COMPOSE_FILE" up --force-recreate -d nginx
sleep 5

# ========== STEP 5: Request real certificate from Let's Encrypt ==========
log_info "Step 5/5: Requesting Let's Encrypt certificate..."

# Delete dummy certificate
docker compose -f "$COMPOSE_FILE" run --rm --entrypoint "\
    rm -rf /etc/letsencrypt/live/$DOMAIN && \
    rm -rf /etc/letsencrypt/archive/$DOMAIN && \
    rm -rf /etc/letsencrypt/renewal/$DOMAIN.conf" certbot

# Build certbot command
STAGING_ARG=""
if [ "$STAGING" = "1" ]; then
    STAGING_ARG="--staging"
    log_warn "Using Let's Encrypt STAGING server (test certificates)."
fi

# Request the real certificate
docker compose -f "$COMPOSE_FILE" run --rm --entrypoint "\
    certbot certonly --webroot -w /var/www/certbot \
    $STAGING_ARG \
    --email $EMAIL \
    --rsa-key-size $RSA_KEY_SIZE \
    -d $DOMAIN \
    -d www.$DOMAIN \
    --agree-tos \
    --no-eff-email \
    --force-renewal" certbot

# ========== STEP 6: Reload Nginx with real certificate ==========
log_info "Reloading Nginx with real SSL certificate..."
docker compose -f "$COMPOSE_FILE" exec nginx nginx -s reload

echo ""
log_info "=========================================="
log_info "  ✅ SSL Setup Complete!"
log_info "=========================================="
echo ""
log_info "Your site is now available at:"
log_info "  🔒 https://$DOMAIN"
log_info "  🔒 https://www.$DOMAIN"
echo ""
log_info "Certificate auto-renewal is handled by the"
log_info "certbot container (checks every 12 hours)."
echo ""
if [ "$STAGING" = "1" ]; then
    log_warn "⚠️  You used STAGING mode. Browsers will show"
    log_warn "   a warning. Re-run with SSL_STAGING=0 for"
    log_warn "   production certificates."
fi
