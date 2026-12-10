import { expect, test } from '@playwright/test';
import path from 'node:path';

test.describe('Mobile Web E2E - Fund Transfers & Error Boundaries', () => {
  test('TC-MOB-005: executes valid transfer and shows receipt with Transaction & Correlation IDs', async ({ page }, testInfo) => {
    await page.goto('/');
    await page.getByTestId('input-username').fill('qa_primary');
    await page.getByTestId('btn-biometric-open').click();
    await page.getByTestId('btn-biometric-confirm').click();

    await expect(page.getByTestId('dashboard-view')).toBeVisible();
    await page.getByTestId('input-to-account').fill('MB-2001-0001');
    await page.getByTestId('input-amount').fill('15.00');
    await page.getByTestId('input-reference').fill('Playwright Mobile Transfer');
    await page.getByTestId('btn-submit-transfer').click();

    const receipt = page.getByTestId('transfer-receipt');
    await expect(receipt).toBeVisible();
    await expect(receipt).toContainText('Transfer COMPLETED');
    await expect(receipt).toContainText('TxID=');

    const safeProject = testInfo.project.name.toLowerCase().replace(/\s+/g, '-');
    await page.screenshot({
      path: path.resolve('..', 'evidence', 'playwright', 'screenshots', `${safeProject}-transfer-receipt.png`),
      fullPage: true
    });
  });

  test('TC-MOB-006: rejects overdraft transfer from low-balance account', async ({ page }) => {
    await page.goto('/');
    await page.getByTestId('input-username').fill('qa_low_balance');
    await page.getByTestId('input-password').fill('QaPass123!');
    await page.getByTestId('btn-login').click();

    await expect(page.getByTestId('dashboard-view')).toBeVisible();
    await page.getByTestId('input-to-account').fill('MB-2001-0001');
    await page.getByTestId('input-amount').fill('500.00');
    await page.getByTestId('btn-submit-transfer').click();

    await expect(page.getByTestId('transfer-error')).toBeVisible();
    await expect(page.getByTestId('transfer-error')).toContainText('ERR_INSUFFICIENT_FUNDS');
  });

  test('TC-MOB-007: rejects transfer exceeding daily limit with ERR_DAILY_LIMIT_EXCEEDED', async ({ page }) => {
    await page.goto('/');
    await page.getByTestId('input-username').fill('qa_primary');
    await page.getByTestId('input-password').fill('QaPass123!');
    await page.getByTestId('btn-login').click();

    await expect(page.getByTestId('dashboard-view')).toBeVisible();
    await page.getByTestId('input-to-account').fill('MB-2001-0001');
    await page.getByTestId('input-amount').fill('2500.00');
    await page.getByTestId('input-reference').fill('Daily limit UI boundary');
    await page.getByTestId('btn-submit-transfer').click();

    await expect(page.getByTestId('transfer-error')).toBeVisible();
    await expect(page.getByTestId('transfer-error')).toContainText('ERR_DAILY_LIMIT_EXCEEDED');
  });
});
