#!/usr/bin/env zsh
# Writes the Stripe CLI webhook secret into .env, then forwards sandbox events to the API.
set -euo pipefail
source ~/.zshrc >/dev/null 2>&1 || true
cd "$(dirname "$0")/.."
secret=$(stripe listen --print-secret)
if grep -q '^STRIPE_WEBHOOK_SECRET=' .env; then
  sed -i '' "s|^STRIPE_WEBHOOK_SECRET=.*|STRIPE_WEBHOOK_SECRET=$secret|" .env
else
  echo "STRIPE_WEBHOOK_SECRET=$secret" >> .env
fi
echo "STRIPE_WEBHOOK_SECRET written to .env (restart the API if it was already running)"
exec stripe listen --forward-to localhost:8080/api/webhooks/stripe \
  --events checkout.session.completed,checkout.session.expired,charge.refunded,refund.updated
