import { expect } from '@wdio/globals';
import { LoginPage } from '../pages/LoginPage';
import { DashboardPage } from '../pages/DashboardPage';

describe('Mobile E2E - Balance Inquiry & Masking', () => {
  const loginPage = new LoginPage();
  const dashboardPage = new DashboardPage();

  beforeEach(async () => {
    await loginPage.open();
    await loginPage.loginWithPassword('qa_primary', 'QaPass123!');
  });

  it('TC-MOB-004: displays formatted USD balance and toggles privacy mask', async () => {
    const initialBalance = await dashboardPage.getDisplayedBalance();
    expect(initialBalance).toContain('USD');

    await dashboardPage.toggleBalanceMask();
    expect(await dashboardPage.getDisplayedBalance()).toBe('••••••');

    await dashboardPage.toggleBalanceMask();
    expect(await dashboardPage.getDisplayedBalance()).toBe(initialBalance);
  });
});
