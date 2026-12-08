import React, { useState } from 'react';
import { SalonObligation, SavingsGoal, Currency, Language } from '../types';
import { translations } from '../i18n';
import { formatCurrency } from '../utils/formatters';
import { Plus, Calendar, Trash2, Edit, Calculator, ShieldCheck, TrendingDown, DollarSign } from 'lucide-react';
import confetti from 'canvas-confetti';

interface SalonObligationsViewProps {
  obligations: SalonObligation[];
  savingsGoals: SavingsGoal[];
  currency: Currency;
  language: Language;
  onSaveObligation: (obl: Omit<SalonObligation, 'id' | 'accumulatedAmount' | 'status'>, id?: string) => void;
  onDeleteObligation: (id: string) => void;
  onNightlyClosing: (dailyIncome: number, dailyExpense: number) => void;
  balanceBuffer: number;
}

export const SalonObligationsView: React.FC<SalonObligationsViewProps> = ({
  obligations,
  savingsGoals,
  currency,
  language,
  onSaveObligation,
  onDeleteObligation,
  onNightlyClosing,
  balanceBuffer,
}) => {
  const t = translations[language];

  const [isModalOpen, setIsModalOpen] = useState(false);
  const [editingId, setEditingId] = useState<string | null>(null);
  const [title, setTitle] = useState('');
  const [totalAmount, setTotalAmount] = useState('');
  const [dueDate, setDueDate] = useState('');

  // Nightly Closing State
  const [nightlyIncome, setNightlyIncome] = useState('');
  const [nightlyExpense, setNightlyExpense] = useState('');
  const [lastClosedResult, setLastClosedResult] = useState<{
    income: number;
    totalDeduction: number;
    netForLiving: number;
    expense: number;
    finalBuffer: number;
  } | null>(null);

  const today = new Date();

  const calculateDaysRemaining = (dateStr: string) => {
    const due = new Date(dateStr);
    const diffTime = due.getTime() - today.getTime();
    const diffDays = Math.ceil(diffTime / (1000 * 60 * 60 * 24));
    return Math.max(1, diffDays);
  };

  const handleOpenAdd = (obl?: SalonObligation) => {
    if (obl) {
      setEditingId(obl.id);
      setTitle(obl.title);
      setTotalAmount(obl.totalAmount.toString());
      setDueDate(obl.dueDate);
    } else {
      setEditingId(null);
      setTitle('');
      setTotalAmount('');
      setDueDate(new Date().toISOString().split('T')[0]);
    }
    setIsModalOpen(true);
  };

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    const amt = parseFloat(totalAmount);
    if (!title.trim() || isNaN(amt) || amt <= 0 || !dueDate) return;

    onSaveObligation({
      title,
      totalAmount: amt,
      dueDate,
      currency,
    }, editingId || undefined);

    setIsModalOpen(false);
    confetti({ particleCount: 40, spread: 50, origin: { y: 0.8 } });
  };

  const handleClosingSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    const inc = parseFloat(nightlyIncome) || 0;
    const exp = parseFloat(nightlyExpense) || 0;

    // Calculate total daily set-asides for active obligations
    let totalDailyObligation = 0;
    obligations.filter(o => o.status === 'active').forEach(obl => {
      const days = calculateDaysRemaining(obl.dueDate);
      const remainingToPay = obl.totalAmount - obl.accumulatedAmount;
      const dailyReq = remainingToPay > 0 ? Math.round(remainingToPay / days) : 0;
      totalDailyObligation += dailyReq;
    });

    const netLiving = Math.max(0, inc - totalDailyObligation);
    const finalLeftover = Math.max(0, netLiving - exp);

    onNightlyClosing(inc, exp);
    setLastClosedResult({
      income: inc,
      totalDeduction: totalDailyObligation,
      netForLiving: netLiving,
      expense: exp,
      finalBuffer: finalLeftover
    });
    setNightlyIncome('');
    setNightlyExpense('');
    confetti({ particleCount: 70, spread: 80, origin: { y: 0.7 } });
  };

  return (
    <div className="space-y-6 animate-fadeIn">
      
      {/* Top Banner & Header */}
      <div className="flex flex-col sm:flex-row items-start sm:items-center justify-between gap-4 bg-white dark:bg-slate-900 p-6 rounded-2xl border border-slate-200 dark:border-slate-800 shadow-sm">
        <div>
          <h2 className="text-xl font-bold text-slate-800 dark:text-slate-100">{t.salonDebts}</h2>
          <p className="text-xs text-slate-500 dark:text-slate-400">محاسبه خودکار سهم روزانه اجاره‌ها، اقساط و حسابرسی شبانه درآمد آرایشگاه</p>
        </div>
        <button
          onClick={() => handleOpenAdd()}
          className="flex items-center gap-2 px-5 py-2.5 rounded-xl bg-emerald-500 text-white font-bold text-sm shadow-lg shadow-emerald-500/20 hover:bg-emerald-600 transition cursor-pointer"
        >
          <Plus className="w-4 h-4" />
          <span>{t.addObligation}</span>
        </button>
      </div>

      {/* Nightly Closing Audit Card */}
      <div className="bg-gradient-to-r from-slate-900 to-slate-800 text-white p-6 rounded-2xl shadow-xl space-y-4">
        <div className="flex items-center justify-between">
          <div className="flex items-center gap-3">
            <div className="w-10 h-10 rounded-xl bg-emerald-500/20 text-emerald-400 flex items-center justify-center">
              <Calculator className="w-5 h-5" />
            </div>
            <div>
              <h3 className="font-bold text-base">{t.nightlyClosing}</h3>
              <p className="text-xs text-slate-400">ثبت درآمد امشب و کسر خودکار سهم تعهدات و اقساط</p>
            </div>
          </div>
          <div className="text-end">
            <span className="text-xs text-slate-400 block">{t.balanceBuffer} (ذخیره)</span>
            <span className="text-lg font-extrabold text-emerald-400">{formatCurrency(balanceBuffer, currency)}</span>
          </div>
        </div>

        <form onSubmit={handleClosingSubmit} className="grid grid-cols-1 sm:grid-cols-3 gap-3 pt-2">
          <div>
            <label className="block text-xs font-medium text-slate-300 mb-1">{t.income}</label>
            <input
              type="number"
              required
              min="0"
              value={nightlyIncome}
              onChange={(e) => setNightlyIncome(e.target.value)}
              placeholder="مثال: ۴,۵۰۰,۰۰۰"
              className="w-full px-4 py-2.5 rounded-xl bg-slate-800 border border-slate-700 text-white text-sm focus:outline-none focus:ring-2 focus:ring-emerald-500"
            />
          </div>
          <div>
            <label className="block text-xs font-medium text-slate-300 mb-1">{t.dailyLivingExpenses} (اختیاری)</label>
            <input
              type="number"
              min="0"
              value={nightlyExpense}
              onChange={(e) => setNightlyExpense(e.target.value)}
              placeholder="خرید امروز..."
              className="w-full px-4 py-2.5 rounded-xl bg-slate-800 border border-slate-700 text-white text-sm focus:outline-none focus:ring-2 focus:ring-emerald-500"
            />
          </div>
          <div className="flex items-end">
            <button
              type="submit"
              className="w-full py-2.5 rounded-xl bg-emerald-500 hover:bg-emerald-600 font-bold text-sm shadow-md transition cursor-pointer"
            >
              حسابرسی و بستن حساب امشب
            </button>
          </div>
        </form>

        {lastClosedResult && (
          <div className="bg-slate-800/80 p-4 rounded-xl border border-slate-700 mt-3 text-xs space-y-1.5 animate-fadeIn">
            <div className="font-bold text-emerald-400 text-sm mb-1">نتیجه حسابرسی امشب:</div>
            <div className="flex justify-between">
              <span className="text-slate-300">درآمد ثبت‌شده امشب:</span>
              <span className="font-bold">{formatCurrency(lastClosedResult.income, currency)}</span>
            </div>
            <div className="flex justify-between">
              <span className="text-slate-300">کسر خودکار سهم تعهدات و اقساط:</span>
              <span className="font-bold text-rose-400">-{formatCurrency(lastClosedResult.totalDeduction, currency)}</span>
            </div>
            <div className="flex justify-between border-t border-slate-700 pt-1.5">
              <span className="text-slate-200 font-semibold">{t.netAvailableForLiving}:</span>
              <span className="font-bold text-emerald-400">{formatCurrency(lastClosedResult.netForLiving, currency)}</span>
            </div>
            <div className="flex justify-between">
              <span className="text-slate-300">خرید مایحتاج انجام شده:</span>
              <span className="font-bold">-{formatCurrency(lastClosedResult.expense, currency)}</span>
            </div>
            <div className="flex justify-between border-t border-slate-700 pt-1.5 font-bold text-amber-400">
              <span>انتقال به صندوق بالانس (ذخیره روزهای کم‌درآمد):</span>
              <span>+{formatCurrency(lastClosedResult.finalBuffer, currency)}</span>
            </div>
          </div>
        )}
      </div>

      {/* Obligations Grid */}
      <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-6">
        {obligations.map(obl => {
          const remainingDays = calculateDaysRemaining(obl.dueDate);
          const remainingAmount = Math.max(0, obl.totalAmount - obl.accumulatedAmount);
          const dailyRequired = remainingAmount > 0 ? Math.round(remainingAmount / remainingDays) : 0;

          return (
            <div key={obl.id} className="bg-white dark:bg-slate-900 p-6 rounded-2xl border border-slate-200 dark:border-slate-800 shadow-sm flex flex-col justify-between group hover:border-emerald-500/50 transition">
              <div>
                <div className="flex items-center justify-between mb-3">
                  <span className="text-xs font-semibold px-3 py-1 rounded-full bg-emerald-500/10 text-emerald-600 dark:text-emerald-400">
                    {obl.title}
                  </span>
                  <div className="flex items-center gap-1">
                    <button
                      onClick={() => handleOpenAdd(obl)}
                      className="p-1.5 rounded-lg text-slate-400 hover:text-blue-500 hover:bg-blue-50 dark:hover:bg-slate-800 transition"
                      title={t.edit}
                    >
                      <Edit className="w-4 h-4" />
                    </button>
                    <button
                      onClick={() => onDeleteObligation(obl.id)}
                      className="p-1.5 rounded-lg text-slate-400 hover:text-rose-500 hover:bg-rose-50 dark:hover:bg-slate-800 transition"
                      title={t.delete}
                    >
                      <Trash2 className="w-4 h-4" />
                    </button>
                  </div>
                </div>

                <div className="space-y-2 mb-4">
                  <div className="flex justify-between text-sm">
                    <span className="text-slate-500">{t.totalAmount}:</span>
                    <span className="font-bold text-slate-800 dark:text-slate-100">{formatCurrency(obl.totalAmount, obl.currency)}</span>
                  </div>
                  <div className="flex justify-between text-sm">
                    <span className="text-slate-500">{t.remainingDays}:</span>
                    <span className="font-semibold text-amber-600 dark:text-amber-400 flex items-center gap-1">
                      <Calendar className="w-3.5 h-3.5" />
                      {remainingDays} روز
                    </span>
                  </div>
                  <div className="flex justify-between text-sm">
                    <span className="text-slate-500">{t.dueDate}:</span>
                    <span className="text-slate-600 dark:text-slate-300 font-medium">{obl.dueDate}</span>
                  </div>
                </div>
              </div>

              {/* Daily Required Box */}
              <div className="p-3.5 rounded-xl bg-emerald-500/5 dark:bg-emerald-500/10 border border-emerald-500/20 space-y-1">
                <div className="text-xs text-emerald-700 dark:text-emerald-400 font-semibold">{t.dailyRequired}:</div>
                <div className="text-lg font-extrabold text-emerald-600 dark:text-emerald-400">
                  {formatCurrency(dailyRequired, obl.currency)}
                </div>
                <div className="text-[11px] text-slate-400 pt-1 border-t border-emerald-500/10">
                  {t.accumulatedAmount}: {formatCurrency(obl.accumulatedAmount, obl.currency)}
                </div>
              </div>
            </div>
          );
        })}
      </div>

      {/* Add / Edit Modal */}
      {isModalOpen && (
        <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-black/50 backdrop-blur-sm animate-fadeIn">
          <div className="bg-white dark:bg-slate-900 rounded-2xl w-full max-w-md shadow-2xl border border-slate-200 dark:border-slate-800 overflow-hidden">
            <div className="flex items-center justify-between px-6 py-4 border-b border-slate-100 dark:border-slate-800">
              <h2 className="text-lg font-bold text-slate-800 dark:text-slate-100">{t.addObligation}</h2>
              <button onClick={() => setIsModalOpen(false)} className="p-1.5 rounded-lg text-slate-400 hover:text-slate-600">
                ✕
              </button>
            </div>
            <form onSubmit={handleSubmit} className="p-6 space-y-4">
              <div>
                <label className="block text-xs font-semibold text-slate-600 dark:text-slate-400 mb-1">{t.obligationTitle}</label>
                <input
                  type="text"
                  required
                  value={title}
                  onChange={(e) => setTitle(e.target.value)}
                  placeholder="مثال: اجاره مغازه، اقساط بانک..."
                  className="w-full px-4 py-2.5 rounded-xl bg-slate-50 dark:bg-slate-800 border border-slate-200 dark:border-slate-700 text-slate-800 dark:text-slate-100 text-sm focus:outline-none focus:ring-2 focus:ring-emerald-500"
                />
              </div>

              <div>
                <label className="block text-xs font-semibold text-slate-600 dark:text-slate-400 mb-1">{t.totalAmount}</label>
                <input
                  type="number"
                  required
                  min="1"
                  value={totalAmount}
                  onChange={(e) => setTotalAmount(e.target.value)}
                  placeholder="0"
                  className="w-full px-4 py-2.5 rounded-xl bg-slate-50 dark:bg-slate-800 border border-slate-200 dark:border-slate-700 text-slate-800 dark:text-slate-100 text-sm focus:outline-none focus:ring-2 focus:ring-emerald-500"
                />
              </div>

              <div>
                <label className="block text-xs font-semibold text-slate-600 dark:text-slate-400 mb-1">{t.dueDate}</label>
                <input
                  type="date"
                  required
                  value={dueDate}
                  onChange={(e) => setDueDate(e.target.value)}
                  className="w-full px-3 py-2.5 rounded-xl bg-slate-50 dark:bg-slate-800 border border-slate-200 dark:border-slate-700 text-slate-800 dark:text-slate-100 text-sm focus:outline-none focus:ring-2 focus:ring-emerald-500"
                />
              </div>

              <div className="flex items-center justify-end gap-3 pt-3">
                <button
                  type="button"
                  onClick={() => setIsModalOpen(false)}
                  className="px-4 py-2 rounded-xl text-sm font-medium text-slate-600 dark:text-slate-400 hover:bg-slate-100 dark:hover:bg-slate-800 transition"
                >
                  {t.cancel}
                </button>
                <button
                  type="submit"
                  className="px-5 py-2 rounded-xl text-sm font-medium bg-emerald-500 text-white shadow-lg shadow-emerald-500/20 hover:bg-emerald-600 transition"
                >
                  {t.save}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

    </div>
  );
};
