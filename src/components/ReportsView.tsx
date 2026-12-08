import React from 'react';
import { Transaction, Category, Currency, Language } from '../types';
import { translations } from '../i18n';
import { formatCurrency } from '../utils/formatters';
import { ResponsiveContainer, BarChart, Bar, XAxis, YAxis, Tooltip, PieChart, Pie, Cell } from 'recharts';

interface ReportsViewProps {
  transactions: Transaction[];
  categories: Category[];
  currency: Currency;
  language: Language;
}

export const ReportsView: React.FC<ReportsViewProps> = ({
  transactions,
  categories,
  currency,
  language,
}) => {
  const t = translations[language];

  const totalIncome = transactions.filter(t => t.type === 'income').reduce((a, b) => a + b.amount, 0);
  const totalExpense = transactions.filter(t => t.type === 'expense').reduce((a, b) => a + b.amount, 0);

  const barData = [
    { name: t.income, amount: totalIncome },
    { name: t.expense, amount: totalExpense },
  ];

  // Category breakdown for expenses
  const expenseCategories = categories.filter(c => c.type === 'expense');
  const pieData = expenseCategories.map(cat => {
    const sum = transactions
      .filter(tx => tx.type === 'expense' && tx.categoryId === cat.id)
      .reduce((a, b) => a + b.amount, 0);
    return {
      name: language === 'fa' ? cat.nameFa : cat.nameEn,
      value: sum,
    };
  }).filter(item => item.value > 0);

  const COLORS = ['#10b981', '#3b82f6', '#6366f1', '#f43f5e', '#f59e0b', '#8b5cf6', '#ec4899', '#14b8a6'];

  return (
    <div className="space-y-6 animate-fadeIn">
      
      <div className="bg-white dark:bg-slate-900 p-6 rounded-2xl border border-slate-200 dark:border-slate-800 shadow-sm">
        <h2 className="text-xl font-bold text-slate-800 dark:text-slate-100 mb-1">{t.reports}</h2>
        <p className="text-xs text-slate-500 dark:text-slate-400">تحلیل جامع درآمدها و هزینه‌ها به تفکیک نمودارها</p>
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        
        {/* Income vs Expense Bar Chart */}
        <div className="bg-white dark:bg-slate-900 p-6 rounded-2xl border border-slate-200 dark:border-slate-800 shadow-sm">
          <h3 className="font-bold text-slate-800 dark:text-slate-100 mb-4">{t.incomeVsExpense}</h3>
          <div className="h-72 w-full">
            <ResponsiveContainer width="100%" height="100%">
              <BarChart data={barData}>
                <XAxis dataKey="name" stroke="#94a3b8" fontSize={12} />
                <YAxis stroke="#94a3b8" fontSize={12} />
                <Tooltip formatter={(val: any) => formatCurrency(Number(val) || 0, currency)} />
                <Bar dataKey="amount" fill="#10b981" radius={[8, 8, 0, 0]} />
              </BarChart>
            </ResponsiveContainer>
          </div>
        </div>

        {/* Expense by Category */}
        <div className="bg-white dark:bg-slate-900 p-6 rounded-2xl border border-slate-200 dark:border-slate-800 shadow-sm">
          <h3 className="font-bold text-slate-800 dark:text-slate-100 mb-4">{t.expenseByCategory}</h3>
          <div className="h-72 w-full flex items-center justify-center">
            {pieData.length === 0 ? (
              <span className="text-slate-400 text-sm">{t.noData}</span>
            ) : (
              <ResponsiveContainer width="100%" height="100%">
                <PieChart>
                  <Pie
                    data={pieData}
                    cx="50%"
                    cy="50%"
                    innerRadius={60}
                    outerRadius={90}
                    paddingAngle={4}
                    dataKey="value"
                    label={({ name, percent }: { name?: string; percent?: number }) => `${name ?? ''} (${((percent ?? 0) * 100).toFixed(0)}%)`}
                  >
                    {pieData.map((_, index) => (
                      <Cell key={`cell-${index}`} fill={COLORS[index % COLORS.length]} />
                    ))}
                  </Pie>
                  <Tooltip formatter={(val: any) => formatCurrency(Number(val) || 0, currency)} />
                </PieChart>
              </ResponsiveContainer>
            )}
          </div>
        </div>

      </div>

    </div>
  );
};
