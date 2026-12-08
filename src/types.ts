export type TransactionType = 'income' | 'expense' | 'transfer';
export type AccountType = 'cash' | 'bank' | 'card' | 'savings';
export type Currency = 'IRT' | 'IRR' | 'USD' | 'EUR';
export type Language = 'fa' | 'en';
export type DebtType = 'lent' | 'borrowed';
export type DebtStatus = 'active' | 'settled';

export interface Account {
  id: string;
  name: string;
  type: AccountType;
  balance: number;
  currency: Currency;
  accountNumber?: string;
  icon: string;
  color: string;
}

export interface Category {
  id: string;
  nameFa: string;
  nameEn: string;
  type: 'income' | 'expense';
  icon: string;
  color: string;
}

export interface Transaction {
  id: string;
  type: TransactionType;
  amount: number;
  currency: Currency;
  categoryId: string;
  accountId: string;
  targetAccountId?: string;
  date: string;
  description: string;
  payeePayer?: string;
  tags?: string[];
}

export interface DebtPayment {
  id: string;
  amount: number;
  date: string;
  note?: string;
}

export interface Debt {
  id: string;
  personName: string;
  type: DebtType;
  originalAmount: number;
  remainingAmount: number;
  currency: Currency;
  dueDate: string;
  description?: string;
  status: DebtStatus;
  payments: DebtPayment[];
}

export interface SalonObligation {
  id: string;
  title: string; // e.g., اجاره مغازه، اقساط بانک، اجاره خانه
  totalAmount: number;
  dueDate: string; // YYYY-MM-DD
  currency: Currency;
  accumulatedAmount: number; // کل مبلغی که تا امروز کنار گذاشته شده
  status: 'active' | 'settled';
}

export interface SavingsGoal {
  id: string;
  title: string;
  targetAmount: number;
  targetDate: string; // YYYY-MM-DD
  currentAmount: number;
  currency: Currency;
}

export interface DailyClosingLog {
  id: string;
  date: string;
  dailyIncome: number;
  totalObligationAllocated: number;
  savingsAllocated: number;
  netAvailableForLiving: number;
  dailyExpenses: number;
  balanceBuffer: number; // باقیمانده برای روزهای کم درآمد
}

export interface Budget {
  id: string;
  categoryId: string;
  limitAmount: number;
  month: string;
  currency: Currency;
}
