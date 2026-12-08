import React from 'react';
import { Account, Currency, Language } from '../types';
import { translations } from '../i18n';
import { formatCurrency } from '../utils/formatters';
import { Wallet, Building2, CreditCard, PiggyBank, Plus, ArrowRightLeft } from 'lucide-react';

interface AccountsViewProps {
  accounts: Account[];
  currency: Currency;
  language: Language;
  onOpenAddAccount: () => void;
  onOpenTransfer: () => void;
}

export const AccountsView: React.FC<AccountsViewProps> = ({
  accounts,
  currency,
  language,
  onOpenAddAccount,
  onOpenTransfer,
}) => {
  const t = translations[language];

  const getIcon = (type: string) => {
    switch (type) {
      case 'cash': return Wallet;
      case 'savings': return PiggyBank;
      case 'card': return CreditCard;
      default: return Building2;
    }
  };

  return (
    <div className="space-y-6 animate-fadeIn">
      
      <div className="flex flex-col sm:flex-row items-start sm:items-center justify-between gap-4 bg-white dark:bg-slate-900 p-6 rounded-2xl border border-slate-200 dark:border-slate-800 shadow-sm">
        <div>
          <h2 className="text-xl font-bold text-slate-800 dark:text-slate-100">{t.accounts}</h2>
          <p className="text-xs text-slate-500 dark:text-slate-400">مدیریت حساب‌های بانکی، کارت‌ها و کیف پول‌های نقدی</p>
        </div>
        <div className="flex items-center gap-3">
          <button
            onClick={onOpenTransfer}
            className="flex items-center gap-1.5 px-4 py-2.5 rounded-xl bg-slate-100 dark:bg-slate-800 text-slate-700 dark:text-slate-200 font-medium text-sm hover:bg-slate-200 transition cursor-pointer"
          >
            <ArrowRightLeft className="w-4 h-4 text-emerald-500" />
            <span>{t.transferMoney}</span>
          </button>
          <button
            onClick={onOpenAddAccount}
            className="flex items-center gap-2 px-5 py-2.5 rounded-xl bg-emerald-500 text-white font-bold text-sm shadow-lg shadow-emerald-500/20 hover:bg-emerald-600 transition cursor-pointer"
          >
            <Plus className="w-4 h-4" />
            <span>{t.addAccount}</span>
          </button>
        </div>
      </div>

      <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-6">
        {accounts.map(acc => {
          const IconComponent = getIcon(acc.type);
          return (
            <div key={acc.id} className="bg-white dark:bg-slate-900 p-6 rounded-2xl border border-slate-200 dark:border-slate-800 shadow-sm flex flex-col justify-between relative overflow-hidden group hover:border-emerald-500/50 transition">
              <div className="absolute top-0 right-0 w-32 h-32 bg-emerald-500/5 rounded-full blur-2xl -mr-10 -mt-10 group-hover:bg-emerald-500/10 transition" />
              
              <div>
                <div className="flex items-center justify-between mb-4">
                  <div className="w-12 h-12 rounded-2xl bg-emerald-500/10 text-emerald-600 dark:text-emerald-400 flex items-center justify-center">
                    <IconComponent className="w-6 h-6" />
                  </div>
                  <span className="text-xs font-semibold px-3 py-1 rounded-full bg-slate-100 dark:bg-slate-800 text-slate-600 dark:text-slate-300">
                    {acc.type === 'cash' ? t.cash : acc.type === 'savings' ? t.savings : t.bank}
                  </span>
                </div>
                
                <h3 className="font-bold text-slate-800 dark:text-slate-100 text-base mb-1">{acc.name}</h3>
                <p className="text-xs text-slate-400 mb-4">{acc.accountNumber || 'بدون شماره حساب'}</p>
              </div>

              <div className="pt-4 border-t border-slate-100 dark:border-slate-800 flex items-center justify-between">
                <span className="text-xs text-slate-500">{t.balance}</span>
                <span className="text-lg font-extrabold text-slate-800 dark:text-slate-100">
                  {formatCurrency(acc.balance, acc.currency)}
                </span>
              </div>
            </div>
          );
        })}
      </div>

    </div>
  );
};
