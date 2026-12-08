import React from 'react';
import { Currency, Language } from '../types';
import { translations } from '../i18n';
import { Download, Upload, Trash2, Globe, Sun, Moon } from 'lucide-react';

interface SettingsViewProps {
  language: Language;
  setLanguage: (lang: Language) => void;
  currency: Currency;
  setCurrency: (cur: Currency) => void;
  darkMode: boolean;
  setDarkMode: (dark: boolean) => void;
  onExport: () => void;
  onImport: (e: React.ChangeEvent<HTMLInputElement>) => void;
  onClear: () => void;
}

export const SettingsView: React.FC<SettingsViewProps> = ({
  language,
  setLanguage,
  currency,
  setCurrency,
  darkMode,
  setDarkMode,
  onExport,
  onImport,
  onClear,
}) => {
  const t = translations[language];

  return (
    <div className="space-y-6 max-w-3xl mx-auto animate-fadeIn">
      
      <div className="bg-white dark:bg-slate-900 p-6 rounded-2xl border border-slate-200 dark:border-slate-800 shadow-sm">
        <h2 className="text-xl font-bold text-slate-800 dark:text-slate-100 mb-1">{t.settings}</h2>
        <p className="text-xs text-slate-500 dark:text-slate-400">تنظیمات شخصی‌سازی، پشتیبان‌گیری و واحد پول</p>
      </div>

      <div className="bg-white dark:bg-slate-900 p-6 rounded-2xl border border-slate-200 dark:border-slate-800 shadow-sm space-y-6">
        
        {/* Language & Currency */}
        <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
          <div>
            <label className="block text-xs font-semibold text-slate-600 dark:text-slate-400 mb-2">{t.language}</label>
            <select
              value={language}
              onChange={(e) => setLanguage(e.target.value as Language)}
              className="w-full px-4 py-2.5 rounded-xl bg-slate-50 dark:bg-slate-800 border border-slate-200 dark:border-slate-700 text-slate-800 dark:text-slate-100 text-sm focus:outline-none focus:ring-2 focus:ring-emerald-500"
            >
              <option value="fa">{t.persian}</option>
              <option value="en">{t.english}</option>
            </select>
          </div>

          <div>
            <label className="block text-xs font-semibold text-slate-600 dark:text-slate-400 mb-2">{t.currency}</label>
            <select
              value={currency}
              onChange={(e) => setCurrency(e.target.value as Currency)}
              className="w-full px-4 py-2.5 rounded-xl bg-slate-50 dark:bg-slate-800 border border-slate-200 dark:border-slate-700 text-slate-800 dark:text-slate-100 text-sm focus:outline-none focus:ring-2 focus:ring-emerald-500"
            >
              <option value="IRT">{t.toman}</option>
              <option value="IRR">{t.rial}</option>
              <option value="USD">{t.usd}</option>
              <option value="EUR">{t.eur}</option>
            </select>
          </div>
        </div>

        {/* Theme Toggle */}
        <div className="pt-4 border-t border-slate-100 dark:border-slate-800 flex items-center justify-between">
          <div>
            <h4 className="font-bold text-slate-800 dark:text-slate-100 text-sm">{t.theme}</h4>
            <p className="text-xs text-slate-400">تغییر حالت تاریک و روشن رابط کاربری</p>
          </div>
          <button
            onClick={() => setDarkMode(!darkMode)}
            className="flex items-center gap-2 px-4 py-2 rounded-xl bg-slate-100 dark:bg-slate-800 text-slate-700 dark:text-slate-200 text-sm font-medium hover:bg-slate-200 transition"
          >
            {darkMode ? <Sun className="w-4 h-4 text-amber-400" /> : <Moon className="w-4 h-4 text-slate-600" />}
            <span>{darkMode ? t.lightMode : t.darkMode}</span>
          </button>
        </div>

        {/* Backup & Restore */}
        <div className="pt-4 border-t border-slate-100 dark:border-slate-800 space-y-4">
          <h4 className="font-bold text-slate-800 dark:text-slate-100 text-sm">پشتیبان‌گیری و بازیابی اطلاعات</h4>
          
          <div className="flex flex-wrap gap-3">
            <button
              onClick={onExport}
              className="flex items-center gap-2 px-4 py-2.5 rounded-xl bg-slate-100 dark:bg-slate-800 text-slate-700 dark:text-slate-200 text-sm font-medium hover:bg-slate-200 transition"
            >
              <Download className="w-4 h-4 text-emerald-500" />
              <span>{t.exportData}</span>
            </button>

            <label className="flex items-center gap-2 px-4 py-2.5 rounded-xl bg-slate-100 dark:bg-slate-800 text-slate-700 dark:text-slate-200 text-sm font-medium hover:bg-slate-200 transition cursor-pointer">
              <Upload className="w-4 h-4 text-blue-500" />
              <span>{t.importData}</span>
              <input type="file" accept=".json" onChange={onImport} className="hidden" />
            </label>
          </div>
        </div>

        {/* Clear Data */}
        <div className="pt-4 border-t border-slate-100 dark:border-slate-800 flex items-center justify-between">
          <div>
            <h4 className="font-bold text-rose-600 text-sm">{t.clearData}</h4>
            <p className="text-xs text-slate-400">حذف تمامی اطلاعات و بازنشانی به حالت اولیه</p>
          </div>
          <button
            onClick={onClear}
            className="flex items-center gap-2 px-4 py-2 rounded-xl bg-rose-500/10 text-rose-600 text-sm font-medium hover:bg-rose-500/20 transition"
          >
            <Trash2 className="w-4 h-4" />
            <span>{t.clearData}</span>
          </button>
        </div>

      </div>

    </div>
  );
};
