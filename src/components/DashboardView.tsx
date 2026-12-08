import React from 'react';
import { Transaction, Account, Debt, Category, Currency, Language } from '../types';
import { translations } from '../i18n';
import { formatCurrency } from '../utils/formatters';
import { Wallet, TrendingUp, TrendingDown, PiggyBank, Users, Plus, ArrowLeftRight, Building2, ChevronLeft } from 'lucide-react';
import { ResponsiveContainer, AreaChart, Area, XAxis, YAxis, Tooltip } from 'recharts';

interface DashboardViewProps {
  transactions: Transaction[];
  accounts: Account[];
  debts: Debt[];
  categories: Category[];
  currency: Currency;
  language: Language;
  onOpenAddTx: () => void;
  onOpenTransfer: () => void;
  onNavigate: (tab: any) => void;
}

export const DashboardView: React.FC<DashboardViewProps> = ({
  transactions,
  accounts,
  debts,
  categories,
  currency,
  language,
  onOpenAddTx,
  onNavigate,
}) => {
  const t = translations[language];

  const totalBalance = accounts.reduce((acc, a) => acc + a.balance, 0);
  const totalIncome = transactions.filter(t => t.type === 'income').reduce((acc, t) => acc + t.amount, 0);
  const totalExpense = transactions.filter(t => t.type === 'expense').reduce((acc, t) => acc + t.amount, 0);
  const netSavings = totalIncome - totalExpense;
  const pendingDebts = debts.filter(d => d.status === 'active').reduce((acc, d) => acc + (d.type === 'lent' ? d.remainingAmount : -d.remainingAmount), 0);

  const chartData = [
    { name: 'شروع', income: 0, expense: 0 },
    { name: 'هفته ۱', income: totalIncome * 0.3, expense: totalExpense * 0.2 },
    { name: 'هفته ۲', income: totalIncome * 0.5, expense: totalExpense * 0.5 },
    { name: 'هفته ۳', income: totalIncome * 0.8, expense: totalExpense * 0.7 },
    { name: 'اکنون', income: totalIncome, expense: totalExpense },
  ];

  return (
    <div className="space-y-6 animate-fadeIn">
      
      {/* Top Banner & Quick Stats */}
      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
        
        {/* Total Balance Card */}
        <div className="bg-white dark:bg-slate-900 p-5 rounded-2xl border border-slate-200 dark:border-slate-800 shadow-sm relative overflow-hidden">
          <div className="absolute top-0 right-0 w-32 h-32 bg-emerald-500/10 rounded-full blur-2xl -mr-10 -mt-10 pointer-events-none" />
          <div className="flex items-center justify-between mb-3">
            <span className="text-sm font-medium text-slate-500 dark:text-slate-400">{t.totalBalance}</span>
            <div className="p-2.5 rounded-xl bg-emerald-500/10 text-emerald-600 dark:text-emerald-400">
              <Wallet className="w-5 h-5" />
            </div>
          </div>
          <div className="text-2xl font-bold text-slate-800 dark:text-slate-100 mb-1">
            {formatCurrency(totalBalance, currency)}
          </div>
          <div className="text-xs text-emerald-600 dark:text-emerald-400 font-medium flex items-center gap-1">
            <span>{accounts.length} حساب فعال</span>
          </div>
        </div>

        {/* Total Income Card */}
        <div className="bg-white dark:bg-slate-900 p-5 rounded-2xl border border-slate-200 dark:border-slate-800 shadow-sm relative overflow-hidden">
          <div className="absolute top-0 right-0 w-32 h-32 bg-blue-500/10 rounded-full blur-2xl -mr-10 -mt-10 pointer-events-none" />
          <div className="flex items-center justify-between mb-3">
            <span className="text-sm font-medium text-slate-500 dark:text-slate-400">{t.income}</span>
            <div className="p-2.5 rounded-xl bg-blue-500/10 text-blue-600 dark:text-blue-400">
              <TrendingUp className="w-5 h-5" />
            </div>
          </div>
          <div className="text-2xl font-bold text-slate-800 dark:text-slate-100 mb-1">
            {formatCurrency(totalIncome, currency)}
          </div>
          <div className="text-xs text-blue-600 dark:text-blue-400 font-medium">
            مجموع درآمدهای ثبت‌شده
          </div>
        </div>

        {/* Total Expense Card */}
        <div className="bg-white dark:bg-slate-900 p-5 rounded-2xl border border-slate-200 dark:border-slate-800 shadow-sm relative overflow-hidden">
          <div className="absolute top-0 right-0 w-32 h-32 bg-rose-500/10 rounded-full blur-2xl -mr-10 -mt-10 pointer-events-none" />
          <div className="flex items-center justify-between mb-3">
            <span className="text-sm font-medium text-slate-500 dark:text-slate-400">{t.expense}</span>
            <div className="p-2.5 rounded-xl bg-rose-500/10 text-rose-600 dark:text-rose-400">
              <TrendingDown className="w-5 h-5" />
            </div>
          </div>
          <div className="text-2xl font-bold text-slate-800 dark:text-slate-100 mb-1">
            {formatCurrency(totalExpense, currency)}
          </div>
          <div className="text-xs text-rose-600 dark:text-rose-400 font-medium">
            مجموع هزینه‌های ثبت‌شده
          </div>
        </div>

        {/* Pending Debts Card */}
        <div className="bg-white dark:bg-slate-900 p-5 rounded-2xl border border-slate-200 dark:border-slate-800 shadow-sm relative overflow-hidden">
          <div className="absolute top-0 right-0 w-32 h-32 bg-amber-500/10 rounded-full blur-2xl -mr-10 -mt-10 pointer-events-none" />
          <div className="flex items-center justify-between mb-3">
            <span className="text-sm font-medium text-slate-500 dark:text-slate-400">{t.pendingDebts}</span>
            <div className="p-2.5 rounded-xl bg-amber-500/10 text-amber-600 dark:text-amber-400">
              <Users className="w-5 h-5" />
            </div>
          </div>
          <div className="text-2xl font-bold text-slate-800 dark:text-slate-100 mb-1">
            {formatCurrency(pendingDebts, currency)}
          </div>
          <div className="text-xs text-amber-600 dark:text-amber-400 font-medium">
            {debts.filter(d => d.status === 'active').length} شخص بدهکار/طلبکار
          </div>
        </div>

      </div>

      {/* Quick Actions Bar */}
      <div className="bg-gradient-to-r from-emerald-500 to-teal-600 rounded-2xl p-6 text-white shadow-xl shadow-emerald-500/10 flex flex-col sm:flex-row items-center justify-between gap-4">
        <div>
          <h2 className="text-xl font-bold mb-1">مدیریت هوشمند حساب‌ها</h2>
          <p className="text-emerald-100 text-sm">تراکنش جدید ثبت کنید یا روند مالی خود را بررسی کنید.</p>
        </div>
        <div className="flex items-center gap-3">
          <button
            onClick={onOpenAddTx}
            className="flex items-center gap-2 px-5 py-2.5 rounded-xl bg-white text-emerald-700 font-bold text-sm shadow-md hover:bg-emerald-50 transition cursor-pointer"
          >
            <Plus className="w-4 h-4" />
            <span>{t.addTransaction}</span>
          </button>
        </div>
      </div>

      {/* Charts & Accounts Summary Grid */}
      <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
        
        {/* Cash Flow Trend Chart */}
        <div className="lg:col-span-2 bg-white dark:bg-slate-900 p-6 rounded-2xl border border-slate-200 dark:border-slate-800 shadow-sm">
          <div className="flex items-center justify-between mb-6">
            <h3 className="font-bold text-slate-800 dark:text-slate-100">{t.cashFlowTrend}</h3>
          </div>
          <div className="h-64 w-full">
            <ResponsiveContainer width="100%" height="100%">
              <AreaChart data={chartData}>
                <defs>
                  <linearGradient id="colorInc" x1="0" y1="0" x2="0" y2="1">
                    <stop offset="5%" stopColor="#10b981" stopOpacity={0.3}/>
                    <stop offset="95%" stopColor="#10b981" stopOpacity={0}/>
                  </linearGradient>
                  <linearGradient id="colorExp" x1="0" y1="0" x2="0" y2="1">
                    <stop offset="5%" stopColor="#f43f5e" stopOpacity={0.3}/>
                    <stop offset="95%" stopColor="#f43f5e" stopOpacity={0}/>
                  </linearGradient>
                </defs>
                <XAxis dataKey="name" stroke="#94a3b8" fontSize={12} />
                <YAxis stroke="#94a3b8" fontSize={12} />
                <Tooltip />
                <Area type="monotone" dataKey="income" stroke="#10b981" fillOpacity={1} fill="url(#colorInc)" name={t.income} />
                <Area type="monotone" dataKey="expense" stroke="#f43f5e" fillOpacity={1} fill="url(#colorExp)" name={t.expense} />
              </AreaChart>
            </ResponsiveContainer>
          </div>
        </div>

        {/* Accounts List */}
        <div className="bg-white dark:bg-slate-900 p-6 rounded-2xl border border-slate-200 dark:border-slate-800 shadow-sm flex flex-col">
          <div className="flex items-center justify-between mb-4">
            <h3 className="font-bold text-slate-800 dark:text-slate-100">{t.accounts}</h3>
            <button
              onClick={() => onNavigate('accounts')}
              className="text-xs text-emerald-600 dark:text-emerald-400 font-semibold flex items-center gap-1 hover:underline"
            >
              <span>{t.viewAll}</span>
              <ChevronLeft className="w-4 h-4" />
            </button>
          </div>

          <div className="space-y-3 flex-1 overflow-y-auto">
            {accounts.map(acc => (
              <div key={acc.id} className="flex items-center justify-between p-3.5 rounded-xl bg-slate-50 dark:bg-slate-800/60 border border-slate-100 dark:border-slate-800">
                <div className="flex items-center gap-3">
                  <div className="w-10 h-10 rounded-xl bg-emerald-500/10 text-emerald-600 dark:text-emerald-400 flex items-center justify-center">
                    <Building2 className="w-5 h-5" />
                  </div>
                  <div>
                    <h4 className="font-bold text-slate-800 dark:text-slate-100 text-sm">{acc.name}</h4>
                    <p className="text-xs text-slate-500 dark:text-slate-400">{acc.accountNumber || (acc.type === 'cash' ? t.cash : t.bank)}</p>
                  </div>
                </div>
                <div className="text-end">
                  <div className="font-bold text-slate-800 dark:text-slate-100 text-sm">{formatCurrency(acc.balance, acc.currency)}</div>
                </div>
              </div>
            ))}
          </div>
        </div>

      </div>

      {/* Recent Transactions Table */}
      <div className="bg-white dark:bg-slate-900 p-6 rounded-2xl border border-slate-200 dark:border-slate-800 shadow-sm">
        <div className="flex items-center justify-between mb-4">
          <h3 className="font-bold text-slate-800 dark:text-slate-100">{t.recentTransactions}</h3>
          <button
            onClick={() => onNavigate('transactions')}
            className="text-xs text-emerald-600 dark:text-emerald-400 font-semibold flex items-center gap-1 hover:underline"
          >
            <span>{t.viewAll}</span>
            <ChevronLeft className="w-4 h-4" />
          </button>
        </div>

        <div className="overflow-x-auto">
          <table className="w-full text-right text-sm">
            <thead>
              <tr className="border-b border-slate-100 dark:border-slate-800 text-slate-400 font-semibold text-xs">
                <th className="pb-3 px-4">{t.description}</th>
                <th className="pb-3 px-4">{t.category}</th>
                <th className="pb-3 px-4">{t.account}</th>
                <th className="pb-3 px-4">{t.date}</th>
                <th className="pb-3 px-4 text-end">{t.amount}</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100 dark:divide-slate-800">
              {transactions.slice(0, 5).map(tx => {
                const cat = categories.find(c => c.id === tx.categoryId);
                const acc = accounts.find(a => a.id === tx.accountId);
                return (
                  <tr key={tx.id} className="hover:bg-slate-50/50 dark:hover:bg-slate-800/50 transition">
                    <td className="py-3 px-4 font-medium text-slate-800 dark:text-slate-100">
                      {tx.description || (tx.type === 'transfer' ? t.transferType : cat ? (language === 'fa' ? cat.nameFa : cat.nameEn) : '')}
                    </td>
                    <td className="py-3 px-4 text-slate-600 dark:text-slate-300">
                      {cat ? (language === 'fa' ? cat.nameFa : cat.nameEn) : '-'}
                    </td>
                    <td className="py-3 px-4 text-slate-600 dark:text-slate-300">
                      {acc?.name || '-'}
                    </td>
                    <td className="py-3 px-4 text-slate-500 text-xs">
                      {tx.date}
                    </td>
                    <td className={`py-3 px-4 text-end font-bold ${
                      tx.type === 'income' ? 'text-emerald-600' : tx.type === 'expense' ? 'text-rose-600' : 'text-blue-600'
                    }`}>
                      {tx.type === 'income' ? '+' : tx.type === 'expense' ? '-' : ''}
                      {formatCurrency(tx.amount, tx.currency)}
                    </td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        </div>
      </div>

    </div>
  );
};
