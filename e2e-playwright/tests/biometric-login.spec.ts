import { expect, test } from '@playwright/test';
import path from 'node:path';

test.describe('Mobile Web E2E - Biometric Authentication', () => {
  test('TC-MOB-001: authenticates active user via biometric modal and captures evidence', async ({ page }, testInfo) => {
    await page.goto('/');
    await page.getByTestId('input-username').fill('qa_primary');
    await page.getByTestId('btn-biometric-open').click();

    await expect(page.getByTestId('biometric-modal')).toBeVisible();
    await page.getByTestId('btn-biometric-confirm').click();

    await expect(page.getByTestId('dashboard-view')).toBeVisible();
    await expect(page.getByTestId('auth-method-badge')).toHaveText('BIOMETRIC');
    await expect(page.getByTestId('welcome-user')).toContainText('Julian Ascenzi');

    const safeProject = testInfo.project.name.toLowerCase().replace(/\s+/g, '-');
    await page.screenshot({
      path: path.resolve('..', 'evidence', 'playwright', 'screenshots', `${safeProject}-biometric-dashboard.png`),
      fullPage: true
    });
  });

  test('TC-MOB-002: rejects failed biometric prompt cleanly', async ({ page }) => {
    await page.goto('/');
    await page.getByTestId('input-username').fill('qa_primary');
    await page.getByTestId('btn-biometric-open').click();
    await page.getByTestId('btn-biometric-fail').click();

    await expect(page.getByTestId('auth-error')).toBeVisible();
    await expect(page.getByTestId('auth-error')).toContainText('ERR_BIOMETRIC_INVALID');
  });

  test('TC-MOB-003: denies biometric login for locked user account', async ({ page }) => {
    await page.goto('/');
    await page.getByTestId('input-username').fill('qa_locked');
    await page.getByTestId('btn-biometric-open').click();
    await page.getByTestId('btn-biometric-confirm').click();

    await expect(page.getByTestId('auth-error')).toBeVisible();
    await expect(page.getByTestId('auth-error')).toContainText('ERR_ACCOUNT_LOCKED');
  });

  test('TC-API-005-UI: rejects invalid password credentials with clear banner', async ({ page }) => {
    await page.goto('/');
    await page.getByTestId('input-username').fill('qa_primary');
    await page.getByTestId('input-password').fill('WrongPassword!');
    await page.getByTestId('btn-login').click();

    await expect(page.getByTestId('auth-error')).toBeVisible();
    await expect(page.getByTestId('auth-error')).toContainText('ERR_INVALID_CREDENTIALS');
  });
});
