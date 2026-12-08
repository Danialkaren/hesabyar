import { Account, Category, Transaction, SalonObligation, SavingsGoal, Budget } from './types';

export const initialAccounts: Account[] = [
  {
    id: 'acc-1',
    name: 'صندوق آرایشگاه / Salon Cash',
    type: 'cash',
    balance: 8500000,
    currency: 'IRT',
    icon: 'Wallet',
    color: 'emerald'
  },
  {
    id: 'acc-2',
    name: 'حساب بانکی POS / Bank POS',
    type: 'bank',
    balance: 95000000,
    currency: 'IRT',
    accountNumber: '6104-3378-9921-4412',
    icon: 'Building2',
    color: 'blue'
  }
];

export const initialCategories: Category[] = [
  { id: 'cat-salon-inc', nameFa: 'درآمد خدمات آرایشگاه', nameEn: 'Salon Services Income', type: 'income', icon: 'Scissors', color: 'emerald' },
  { id: 'cat-other-inc', nameFa: 'سایر درآمدها', nameEn: 'Other Income', type: 'income', icon: 'PlusCircle', color: 'teal' },
  
  { id: 'cat-groceries', nameFa: 'خرید مایحتاج و مواد مصرفی', nameEn: 'Groceries & Consumables', type: 'expense', icon: 'ShoppingCart', color: 'rose' },
  { id: 'cat-bills', nameFa: 'قبوض آب، برق، گاز', nameEn: 'Bills & Utilities', type: 'expense', icon: 'Zap', color: 'purple' },
  { id: 'cat-other-exp', nameFa: 'سایر هزینه‌ها', nameEn: 'Other Expenses', type: 'expense', icon: 'Tag', color: 'slate' }
];

const today = new Date();
const getFutureDate = (daysAhead: number) => {
  const d = new Date(today);
  d.setDate(d.getDate() + daysAhead);
  return d.toISOString().split('T')[0];
};

export const initialObligations: SalonObligation[] = [
  {
    id: 'obl-1',
    title: 'اجاره مغازه',
    totalAmount: 30000000,
    dueDate: getFutureDate(20), // 20 days remaining
    currency: 'IRT',
    accumulatedAmount: 5000000,
    status: 'active'
  },
  {
    id: 'obl-2',
    title: 'اقساط وام بانک',
    totalAmount: 12000000,
    dueDate: getFutureDate(10), // 10 days remaining
    currency: 'IRT',
    accumulatedAmount: 4800000,
    status: 'active'
  },
  {
    id: 'obl-3',
    title: 'اجاره خانه',
    totalAmount: 25000000,
    dueDate: getFutureDate(25), // 25 days remaining
    currency: 'IRT',
    accumulatedAmount: 3000000,
    status: 'active'
  }
];

export const initialSavingsGoals: SavingsGoal[] = [
  {
    id: 'sav-1',
    title: 'خرید تجهیزات جدید آرایشگاهی',
    targetAmount: 50000000,
    targetDate: getFutureDate(60),
    currentAmount: 10000000,
    currency: 'IRT'
  }
];

export const initialTransactions: Transaction[] = [
  {
    id: 'tx-1',
    type: 'income',
    amount: 4500000,
    currency: 'IRT',
    categoryId: 'cat-salon-inc',
    accountId: 'acc-2',
    date: today.toISOString().split('T')[0],
    description: 'درآمد کل روزانه آرایشگاه',
    payeePayer: 'مشتریان امروز'
  }
];

export const initialBudgets: Budget[] = [
  {
    id: 'bud-1',
    categoryId: 'cat-groceries',
    limitAmount: 10000000,
    month: '2026-12',
    currency: 'IRT'
  }
];
