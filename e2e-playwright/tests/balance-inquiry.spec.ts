import { expect, test } from '@playwright/test';

test.describe('Mobile Web E2E - Balance Inquiry & Privacy Mask', () => {
  test('TC-MOB-004: loads balance, switches account, and toggles balance masking', async ({ page }) => {
    await page.goto('/');
    await page.getByTestId('input-username').fill('qa_primary');
    await page.getByTestId('input-password').fill('QaPass123!');
    await page.getByTestId('btn-login').click();

    await expect(page.getByTestId('dashboard-view')).toBeVisible();
    const balanceLocator = page.getByTestId('account-balance');
    await expect(balanceLocator).toContainText('USD');

    const originalText = await balanceLocator.innerText();
    await page.getByTestId('btn-toggle-mask').click();
    await expect(balanceLocator).toHaveText('••••••');

    await page.getByTestId('btn-toggle-mask').click();
    await expect(balanceLocator).toHaveText(originalText);

    await page.getByTestId('select-from-account').selectOption('MB-1001-0002');
    await expect(page.getByTestId('active-account-number')).toHaveText('MB-1001-0002');
    await expect(balanceLocator).toContainText('10,000.00');
  });
});
