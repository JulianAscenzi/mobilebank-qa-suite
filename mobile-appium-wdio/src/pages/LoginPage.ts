import { BasePage } from './BasePage';

export class LoginPage extends BasePage {
  public async open(): Promise<void> {
    if (!this.isNativeContext) {
      await browser.url('/');
    }
  }

  public async loginWithPassword(username: string, password: string): Promise<void> {
    await this.typeValue('input-username', username, 'usernameInput');
    await this.typeValue('input-password', password, 'passwordInput');
    await this.tap('btn-login', 'signInButton');
  }

  public async loginWithBiometrics(username: string, succeed = true): Promise<void> {
    await this.typeValue('input-username', username, 'usernameInput');
    await this.tap('btn-biometric-open', 'biometricLoginButton');
    await this.simulateHardwareBiometric(succeed);
  }

  public async getAuthError(): Promise<string> {
    return this.readText('auth-error', 'authErrorBanner');
  }
}
