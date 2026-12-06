// Pays an open Stripe Checkout page (sandbox card 4242) and waits for the redirect to the success URL.
// Run it in installed Chrome: the bundled headless shell never gets past Stripe's loading skeleton.
export async function payStripeCheckout(pg, email) {
  const currency = pg.frameLocator('iframe[src*="elements-inner-currency-selector"]');
  await currency.locator('#currency-usd').check({ force: true, timeout: 10_000 }).catch(() => {});
  const form = pg.frameLocator('iframe[src*="elements-inner-habanero"]');
  await form.locator('#payment-numberInput').waitFor({ timeout: 60_000 });
  const emailInput = form.locator('#linkAuthentication-emailInput');
  if (await emailInput.isEditable().catch(() => false) && !(await emailInput.inputValue())) await emailInput.fill(email);
  await form.locator('#shippingAddress-nameInput').fill('Smoke Test');
  await form.locator('#shippingAddress-countryInput').selectOption('US');
  await form.locator('#shippingAddress-addressLine1Input').fill('1 Market St');
  await form.locator('#shippingAddress-localityInput').fill('San Francisco');
  await form.locator('#shippingAddress-postalCodeInput').fill('94105');
  await form.locator('select[name="administrativeArea"]').selectOption('CA').catch(() => {});
  await form.locator('#payment-numberInput').fill('4242424242424242');
  await form.locator('#payment-expiryInput').fill('12 / 34');
  await form.locator('#payment-cvcInput').fill('123');
  await form.locator('#payment-linkOptInInput').uncheck().catch(() => {});
  // The first click is sometimes swallowed while the form re-validates; a session can only be paid once, so retrying is safe.
  let paidRedirect = false;
  pg.on('request', (r) => { if (/\/checkout\/success/.test(r.url())) paidRedirect = true; });
  for (let i = 0; i < 5 && !paidRedirect; i++) {
    await form.locator('[data-testid="payment-form-submit-button"]').click().catch(() => {});
    for (let t = 0; t < 20 && !paidRedirect; t++) await pg.waitForTimeout(1000);
  }
  if (!paidRedirect) {
    await pg.screenshot({ path: 'checkout-failure.png' });
    throw new Error('Stripe Checkout never redirected to the success URL');
  }
}
