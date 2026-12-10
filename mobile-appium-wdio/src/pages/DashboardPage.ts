import { BasePage } from './BasePage';

export class DashboardPage extends BasePage {
  public async getWelcomeUser(): Promise<string> {
    return this.readText('welcome-user', 'welcomeUserLabel');
  }

  public async getAuthMethodBadge(): Promise<string> {
    return this.readText('auth-method-badge', 'authMethodBadge');
  }

  public async getDisplayedBalance(): Promise<string> {
    return this.readText('account-balance', 'accountBalanceLabel');
  }

  public async getRemainingLimit(): Promise<string> {
    return this.readText('remaining-limit', 'remainingDailyLimitLabel');
  }

  public async toggleBalanceMask(): Promise<void> {
    await this.tap('btn-toggle-mask', 'toggleBalanceMaskButton');
  }

  public async refreshBalance(): Promise<void> {
    await this.tap('btn-refresh-balance', 'refreshBalanceButton');
  }

  public async logout(): Promise<void> {
    await this.tap('btn-logout', 'logoutButton');
  }
}
