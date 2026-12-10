import { expect } from '@wdio/globals';
import { LoginPage } from '../pages/LoginPage';
import { TransferPage } from '../pages/TransferPage';

describe('Mobile E2E - Fund Transfers & Boundaries', () => {
  const loginPage = new LoginPage();
  const transferPage = new TransferPage();

  beforeEach(async () => {
    await loginPage.open();
  });

  it('TC-MOB-005: completes valid fund transfer and displays transaction receipt', async () => {
    await loginPage.loginWithBiometrics('qa_primary', true);
    await transferPage.submitTransfer('MB-2001-0001', '25.00', 'Appium E2E');
    const receipt = await transferPage.getReceiptText();
    expect(receipt).toContain('Transfer COMPLETED');
    expect(receipt).toContain('TxID=');
  });

  it('TC-MOB-006: blocks transfer exceeding available funds for low-balance account', async () => {
    await loginPage.loginWithPassword('qa_low_balance', 'QaPass123!');
    await transferPage.submitTransfer('MB-2001-0001', '999.00', 'Overdraft boundary');
    const err = await transferPage.getTransferError();
    expect(err).toContain('ERR_INSUFFICIENT_FUNDS');
  });
});
