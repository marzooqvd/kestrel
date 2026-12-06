#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."

command -v stripe >/dev/null || { echo "The Stripe CLI is not on PATH. Install it and run 'stripe login' first." >&2; exit 1; }

[ -f .env ] || { echo "Copy .example.env to .env and fill it in first." >&2; exit 1; }

secret=$(stripe listen --print-secret)
grep -v '^STRIPE_WEBHOOK_SECRET=' .env > .env.tmp || [ $? -eq 1 ]
echo "STRIPE_WEBHOOK_SECRET=$secret" >> .env.tmp
mv .env.tmp .env
echo "STRIPE_WEBHOOK_SECRET written to .env. Start or restart the API now."

exec stripe listen --latest --forward-to localhost:8080/api/webhooks/stripe \
  --events checkout.session.completed,checkout.session.expired,charge.refunded,refund.updated
