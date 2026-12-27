export type LedgerType = 'DEPOSIT' | 'RESERVE' | 'RELEASE' | 'CAPTURE';

export type DepositSource = 'SIGNUP' | 'SELF' | 'ADMIN' | 'BOT_REFILL';

export interface LedgerEntry {
  type: LedgerType;
  depositSource: DepositSource | null;
  amount: number;
  lotId: number | null;
  createdAt: string;
}

export interface WalletDetails {
  deposit: number;
  buyingPower: number;
  reserved: number;
  available: number;
  selfDepositRemaining: number;
  recentEntries: LedgerEntry[];
}
