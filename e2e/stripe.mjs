export async function payStripeCheckout(pg, email, { savedCard = false } = {}) {
  const form = pg.frameLocator('iframe[src*="elements-inner-habanero"]');
  await (savedCard ? form.getByText('4242').first() : form.locator('#payment-numberInput')).waitFor({ timeout: 60_000 });

  const emailInput = form.locator('#linkAuthentication-emailInput, #paymentForm-emailInput');
  if (!(await emailInput.inputValue())) await emailInput.fill(email);

  const country = form.locator('#shippingAddress-countryInput');
  if (await country.isEnabled()) await country.selectOption('US');
  await form.locator('select[name="administrativeArea"]').selectOption('CA');
  await form.locator('#shippingAddress-addressLine1Input').fill('1 Market St');
  await form.locator('#shippingAddress-localityInput').fill('San Francisco');
  await form.locator('#shippingAddress-postalCodeInput').fill('94105');
  if (!savedCard) {
    await form.locator('#payment-numberInput').fill('4242424242424242');
    await form.locator('#payment-expiryInput').fill('12 / 34');
    await form.locator('#payment-cvcInput').fill('123');
  }
  await form.locator('#shippingAddress-nameInput').fill('Smoke Test');

  const linkOptIn = form.locator('#payment-linkOptInInput');
  if ((await linkOptIn.count()) && (await linkOptIn.isChecked())) await linkOptIn.uncheck();

  const redirected = pg.waitForRequest(/\/checkout\/success/, { timeout: 60_000 });
  await form.locator('[data-testid="payment-form-submit-button"]').press('Enter');
  await redirected.catch(async (error) => {
    await pg.screenshot({ path: 'checkout-failure.png' });
    throw error;
  });
}
