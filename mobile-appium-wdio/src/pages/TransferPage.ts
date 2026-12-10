import { BasePage } from './BasePage';

export class TransferPage extends BasePage {
  public async submitTransfer(toAccount: string, amount: string, reference: string): Promise<void> {
    await this.typeValue('input-to-account', toAccount, 'destinationAccountInput');
    await this.typeValue('input-amount', amount, 'transferAmountInput');
    await this.typeValue('input-reference', reference, 'transferReferenceInput');
    await this.tap('btn-submit-transfer', 'submitTransferButton');
  }

  public async getReceiptText(): Promise<string> {
    return this.readText('transfer-receipt', 'transferReceiptBanner');
  }

  public async getTransferError(): Promise<string> {
    return this.readText('transfer-error', 'transferErrorBanner');
  }
}
