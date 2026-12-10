import { expect, test } from '@playwright/test';

test.describe('Mobile Web E2E - UI & REST API Consistency', () => {
  test('TC-E2E-007: UI transfer balance update matches REST /balance endpoint', async ({ page, request }) => {
    await page.goto('/');
    await page.getByTestId('input-username').fill('qa_primary');
    await page.getByTestId('input-password').fill('QaPass123!');
    await page.getByTestId('btn-login').click();

    await expect(page.getByTestId('dashboard-view')).toBeVisible();

    const loginResp = await request.post('/api/v1/auth/login', {
      data: { username: 'qa_primary', password: 'QaPass123!' }
    });
    expect(loginResp.status()).toBe(200);
    const { token } = await loginResp.json();

    const beforeApiResp = await request.get('/api/v1/accounts/MB-1001-0001/balance', {
      headers: { Authorization: `Bearer ${token}` }
    });
    const beforeData = await beforeApiResp.json();

    await page.getByTestId('input-to-account').fill('MB-2001-0001');
    await page.getByTestId('input-amount').fill('10.00');
    await page.getByTestId('input-reference').fill('UI-API Sync');
    await page.getByTestId('btn-submit-transfer').click();
    await expect(page.getByTestId('transfer-receipt')).toBeVisible();

    const afterApiResp = await request.get('/api/v1/accounts/MB-1001-0001/balance', {
      headers: { Authorization: `Bearer ${token}` }
    });
    const afterData = await afterApiResp.json();

    expect(Number(afterData.balance)).toBeCloseTo(Number(beforeData.balance) - 10.0, 2);
  });
});
