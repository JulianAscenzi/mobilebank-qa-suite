import { expect } from '@wdio/globals';
import { LoginPage } from '../pages/LoginPage';
import { DashboardPage } from '../pages/DashboardPage';

describe('Mobile E2E - Biometric Authentication Flow', () => {
  const loginPage = new LoginPage();
  const dashboardPage = new DashboardPage();

  beforeEach(async () => {
    await loginPage.open();
  });

  it('TC-MOB-001: authenticates active user via biometric prompt', async () => {
    await loginPage.loginWithBiometrics('qa_primary', true);
    await expect(await dashboardPage.getAuthMethodBadge()).toBe('BIOMETRIC');
    await expect(await dashboardPage.getWelcomeUser()).toContain('Julian Ascenzi');
  });

  it('TC-MOB-002: rejects failed biometric assertion with clear error', async () => {
    await loginPage.loginWithBiometrics('qa_primary', false);
    await expect(await loginPage.getAuthError()).toContain('ERR_BIOMETRIC_INVALID');
  });

  it('TC-MOB-003: denies biometric access for locked account', async () => {
    await loginPage.loginWithBiometrics('qa_locked', true);
    await expect(await loginPage.getAuthError()).toContain('ERR_ACCOUNT_LOCKED');
  });
});
