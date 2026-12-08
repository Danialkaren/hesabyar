import React from 'react';
import { Budget, Category, Transaction, Currency, Language } from '../types';
import { translations } from '../i18n';
import { formatCurrency } from '../utils/formatters';
import { Plus, PieChart, AlertTriangle } from 'lucide-react';

interface BudgetsViewProps {
  budgets: Budget[];
  categories: Category[];
  transactions: Transaction[];
  currency: Currency;
  language: Language;
  onOpenAdd: () => void;
}

export const BudgetsView: React.FC<BudgetsViewProps> = ({
  budgets,
  categories,
  transactions,
  currency,
  language,
  onOpenAdd,
}) => {
  const t = translations[language];

  return (
    <div className="space-y-6 animate-fadeIn">
      
      <div className="flex flex-col sm:flex-row items-start sm:items-center justify-between gap-4 bg-white dark:bg-slate-900 p-6 rounded-2xl border border-slate-200 dark:border-slate-800 shadow-sm">
        <div>
          <h2 className="text-xl font-bold text-slate-800 dark:text-slate-100">{t.budgets}</h2>
          <p className="text-xs text-slate-500 dark:text-slate-400">تنظیم سقف هزینه‌ها برای کنترل بهتر بودجه ماهانه</p>
        </div>
        <button
          onClick={onOpenAdd}
          className="flex items-center gap-2 px-5 py-2.5 rounded-xl bg-emerald-500 text-white font-bold text-sm shadow-lg shadow-emerald-500/20 hover:bg-emerald-600 transition cursor-pointer"
        >
          <Plus className="w-4 h-4" />
          <span>{t.budgets}</span>
        </button>
      </div>

      <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-6">
        {budgets.map(b => {
          const cat = categories.find(c => c.id === b.categoryId);
          // Calculate spent amount for this category in current month
          const spent = transactions
            .filter(tx => tx.type === 'expense' && tx.categoryId === b.categoryId)
            .reduce((acc, tx) => acc + tx.amount, 0);

          const percentage = Math.min(Math.round((spent / b.limitAmount) * 100), 100);
          const isOver = spent > b.limitAmount;

          return (
            <div key={b.id} className="bg-white dark:bg-slate-900 p-6 rounded-2xl border border-slate-200 dark:border-slate-800 shadow-sm flex flex-col justify-between">
              <div>
                <div className="flex items-center justify-between mb-4">
                  <div className="w-10 h-10 rounded-xl bg-emerald-500/10 text-emerald-600 dark:text-emerald-400 flex items-center justify-center">
                    <PieChart className="w-5 h-5" />
                  </div>
                  <span className="text-xs font-semibold px-2.5 py-1 rounded-lg bg-slate-100 dark:bg-slate-800 text-slate-600 dark:text-slate-300">
                    {b.month}
                  </span>
                </div>

                <h3 className="font-bold text-slate-800 dark:text-slate-100 text-base mb-1">
                  {cat ? (language === 'fa' ? cat.nameFa : cat.nameEn) : '-'}
                </h3>
                
                <div className="flex justify-between text-xs text-slate-500 mb-2">
                  <span>{t.spent}: {formatCurrency(spent, currency)}</span>
                  <span>{t.budgetLimit}: {formatCurrency(b.limitAmount, currency)}</span>
                </div>

                {/* Progress Bar */}
                <div className="w-full h-3 bg-slate-100 dark:bg-slate-800 rounded-full overflow-hidden mb-3">
                  <div
                    className={`h-full transition-all duration-500 ${isOver ? 'bg-rose-500' : 'bg-emerald-500'}`}
                    style={{ width: `${percentage}%` }}
                  />
                </div>
              </div>

              <div className="flex items-center justify-between pt-3 border-t border-slate-100 dark:border-slate-800 text-xs">
                <span className="text-slate-400">{percentage}% مصرف شده</span>
                {isOver && (
                  <span className="text-rose-500 font-semibold flex items-center gap-1">
                    <AlertTriangle className="w-3.5 h-3.5" />
                    <span>تجاوز از سقف</span>
                  </span>
                )}
              </div>
            </div>
          );
        })}
      </div>

    </div>
  );
};
