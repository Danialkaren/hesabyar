import React from 'react';
import { Language } from '../types';
import { translations } from '../i18n';
import { LayoutDashboard, ArrowLeftRight, Wallet, Users, PieChart, BarChart3, Settings } from 'lucide-react';

export type TabType = 'dashboard' | 'transactions' | 'accounts' | 'salonDebts' | 'budgets' | 'reports' | 'settings';

interface SidebarProps {
  currentTab: TabType;
  setCurrentTab: (tab: TabType) => void;
  language: Language;
}

export const Sidebar: React.FC<SidebarProps> = ({ currentTab, setCurrentTab, language }) => {
  const t = translations[language];

  const menuItems: { id: TabType; label: string; icon: React.ComponentType<{ className?: string }> }[] = [
    { id: 'dashboard', label: t.dashboard, icon: LayoutDashboard },
    { id: 'transactions', label: t.transactions, icon: ArrowLeftRight },
    { id: 'accounts', label: t.accounts, icon: Wallet },
    { id: 'salonDebts', label: t.salonDebts, icon: Users },
    { id: 'budgets', label: t.budgets, icon: PieChart },
    { id: 'reports', label: t.reports, icon: BarChart3 },
    { id: 'settings', label: t.settings, icon: Settings },
  ];

  return (
    <aside className="w-full lg:w-64 bg-white dark:bg-slate-900 border-b lg:border-b-0 lg:border-e border-slate-200 dark:border-slate-800 p-3 sm:p-4 flex lg:flex-col gap-1.5 overflow-x-auto lg:overflow-x-visible shrink-0">
      {menuItems.map((item) => {
        const Icon = item.icon;
        const isActive = currentTab === item.id;
        return (
          <button
            key={item.id}
            onClick={() => setCurrentTab(item.id)}
            className={`flex items-center gap-3 px-3.5 py-2.5 rounded-xl text-sm font-medium transition whitespace-nowrap cursor-pointer ${
              isActive
                ? 'bg-emerald-500 text-white shadow-md shadow-emerald-500/20'
                : 'text-slate-600 dark:text-slate-400 hover:bg-slate-100 dark:hover:bg-slate-800/60'
            }`}
          >
            <Icon className={`w-5 h-5 ${isActive ? 'text-white' : 'text-slate-500 dark:text-slate-400'}`} />
            <span>{item.label}</span>
          </button>
        );
      })}
    </aside>
  );
};
