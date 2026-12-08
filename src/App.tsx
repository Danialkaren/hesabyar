import React, { useState, useEffect } from 'react';
import { Transaction, Account, SalonObligation, SavingsGoal, Budget, Currency, Language } from './types';
import { initialAccounts, initialCategories, initialTransactions, initialObligations, initialSavingsGoals, initialBudgets } from './initialData';
import { Navbar } from './components/Navbar';
import { Sidebar, TabType } from './components/Sidebar';
import { DashboardView } from './components/DashboardView';
import { TransactionsView } from './components/TransactionsView';
import { AccountsView } from './components/AccountsView';
import { SalonObligationsView } from './components/SalonObligationsView';
import { BudgetsView } from './components/BudgetsView';
import { ReportsView } from './components/ReportsView';
import { SettingsView } from './components/SettingsView';
import { TransactionModal } from './components/TransactionModal';
import { AccountModal } from './components/AccountModal';
import { BudgetModal } from './components/BudgetModal';
import { AIAdvisorModal } from './components/AIAdvisorModal';
import confetti from 'canvas-confetti';

export default function App() {
  const [currentTab, setCurrentTab] = useState<TabType>('dashboard');
  const [language, setLanguage] = useState<Language>('fa');
  const [currency, setCurrency] = useState<Currency>('IRT');
  const [darkMode, setDarkMode] = useState<boolean>(false);

  // Persistent State via localStorage
  const [accounts, setAccounts] = useState<Account[]>(() => {
    const saved = localStorage.getItem('hesabyar_accounts');
    return saved ? JSON.parse(saved) : initialAccounts;
  });

  const [categories] = useState(() => initialCategories);

  const [transactions, setTransactions] = useState<Transaction[]>(() => {
    const saved = localStorage.getItem('hesabyar_transactions');
    return saved ? JSON.parse(saved) : initialTransactions;
  });

  const [obligations, setObligations] = useState<SalonObligation[]>(() => {
    const saved = localStorage.getItem('hesabyar_obligations');
    return saved ? JSON.parse(saved) : initialObligations;
  });

  const [savingsGoals, setSavingsGoals] = useState<SavingsGoal[]>(() => {
    const saved = localStorage.getItem('hesabyar_savings');
    return saved ? JSON.parse(saved) : initialSavingsGoals;
  });

  const [budgets, setBudgets] = useState<Budget[]>(() => {
    const saved = localStorage.getItem('hesabyar_budgets');
    return saved ? JSON.parse(saved) : initialBudgets;
  });

  const [balanceBuffer, setBalanceBuffer] = useState<number>(() => {
    const saved = localStorage.getItem('hesabyar_buffer');
    return saved ? JSON.parse(saved) : 3500000;
  });

  // Modal States
  const [isTxModalOpen, setIsTxModalOpen] = useState(false);
  const [editingTransaction, setEditingTransaction] = useState<Transaction | null>(null);
  const [isAccountModalOpen, setIsAccountModalOpen] = useState(false);
  const [isBudgetModalOpen, setIsBudgetModalOpen] = useState(false);
  const [isAIModalOpen, setIsAIModalOpen] = useState(false);

  useEffect(() => {
    localStorage.setItem('hesabyar_accounts', JSON.stringify(accounts));
  }, [accounts]);

  useEffect(() => {
    localStorage.setItem('hesabyar_transactions', JSON.stringify(transactions));
  }, [transactions]);

  useEffect(() => {
    localStorage.setItem('hesabyar_obligations', JSON.stringify(obligations));
  }, [obligations]);

  useEffect(() => {
    localStorage.setItem('hesabyar_savings', JSON.stringify(savingsGoals));
  }, [savingsGoals]);

  useEffect(() => {
    localStorage.setItem('hesabyar_budgets', JSON.stringify(budgets));
  }, [budgets]);

  useEffect(() => {
    localStorage.setItem('hesabyar_buffer', JSON.stringify(balanceBuffer));
  }, [balanceBuffer]);

  useEffect(() => {
    if (darkMode) {
      document.documentElement.classList.add('dark');
    } else {
      document.documentElement.classList.remove('dark');
    }
  }, [darkMode]);

  useEffect(() => {
    document.documentElement.setAttribute('dir', language === 'fa' ? 'rtl' : 'ltr');
    document.documentElement.setAttribute('lang', language);
  }, [language]);

  const updateAccountBalance = (accountId: string, amountChange: number) => {
    setAccounts(prev => prev.map(acc => {
      if (acc.id === accountId) {
        return { ...acc, balance: acc.balance + amountChange };
      }
      return acc;
    }));
  };

  const handleSaveTransaction = (txData: Omit<Transaction, 'id'>) => {
    if (editingTransaction) {
      if (editingTransaction.type === 'income') {
        updateAccountBalance(editingTransaction.accountId, -editingTransaction.amount);
      } else if (editingTransaction.type === 'expense') {
        updateAccountBalance(editingTransaction.accountId, editingTransaction.amount);
      }
      setTransactions(prev => prev.map(t => t.id === editingTransaction.id ? { ...txData, id: editingTransaction.id } : t));
      setEditingTransaction(null);
    } else {
      const newTx: Transaction = {
        ...txData,
        id: 'tx-' + Date.now(),
      };
      if (txData.type === 'income') {
        updateAccountBalance(txData.accountId, txData.amount);
      } else if (txData.type === 'expense') {
        updateAccountBalance(txData.accountId, -txData.amount);
      }
      setTransactions(prev => [newTx, ...prev]);
      confetti({ particleCount: 50, spread: 60, origin: { y: 0.8 } });
    }
  };

  const handleDeleteTransaction = (id: string) => {
    const tx = transactions.find(t => t.id === id);
    if (tx) {
      if (tx.type === 'income') {
        updateAccountBalance(tx.accountId, -tx.amount);
      } else if (tx.type === 'expense') {
        updateAccountBalance(tx.accountId, tx.amount);
      }
    }
    setTransactions(prev => prev.filter(t => t.id !== id));
  };

  const handleSaveAccount = (accData: Omit<Account, 'id'>) => {
    const newAcc: Account = {
      ...accData,
      id: 'acc-' + Date.now(),
    };
    setAccounts(prev => [...prev, newAcc]);
    confetti({ particleCount: 40, spread: 50, origin: { y: 0.8 } });
  };

  const handleSaveObligation = (oblData: Omit<SalonObligation, 'id' | 'accumulatedAmount' | 'status'>, id?: string) => {
    if (id) {
      setObligations(prev => prev.map(o => o.id === id ? { ...o, ...oblData } : o));
    } else {
      const newObl: SalonObligation = {
        ...oblData,
        id: 'obl-' + Date.now(),
        accumulatedAmount: 0,
        status: 'active',
      };
      setObligations(prev => [newObl, ...prev]);
    }
  };

  const handleDeleteObligation = (id: string) => {
    setObligations(prev => prev.filter(o => o.id !== id));
  };

  const handleNightlyClosing = (dailyIncome: number, dailyExpense: number) => {
    // Add income transaction
    const incTx: Transaction = {
      id: 'tx-' + Date.now(),
      type: 'income',
      amount: dailyIncome,
      currency,
      categoryId: categories[0].id,
      accountId: accounts[0].id,
      date: new Date().toISOString().split('T')[0],
      description: 'درآمد شبانه آرایشگاه',
    };

    // Calculate deductions
    let totalDeduction = 0;
    const todayDate = new Date();
    const updatedObligations = obligations.map(obl => {
      const due = new Date(obl.dueDate);
      const diffDays = Math.max(1, Math.ceil((due.getTime() - todayDate.getTime()) / (1000 * 60 * 60 * 24)));
      const rem = Math.max(0, obl.totalAmount - obl.accumulatedAmount);
      const dailyReq = rem > 0 ? Math.round(rem / diffDays) : 0;
      totalDeduction += dailyReq;

      return {
        ...obl,
        accumulatedAmount: obl.accumulatedAmount + dailyReq
      };
    });

    setObligations(updatedObligations);
    updateAccountBalance(accounts[0].id, dailyIncome);

    const netLiving = Math.max(0, dailyIncome - totalDeduction);
    const leftover = Math.max(0, netLiving - dailyExpense);
    setBalanceBuffer(prev => prev + leftover);

    if (dailyExpense > 0) {
      const expTx: Transaction = {
        id: 'tx-exp-' + Date.now(),
        type: 'expense',
        amount: dailyExpense,
        currency,
        categoryId: categories[2]?.id || categories[0].id,
        accountId: accounts[0].id,
        date: new Date().toISOString().split('T')[0],
        description: 'خرید مایحتاج روزانه از سهم معیشت',
      };
      setTransactions(prev => [incTx, expTx, ...prev]);
    } else {
      setTransactions(prev => [incTx, ...prev]);
    }
  };

  const handleSaveBudget = (budgetData: Omit<Budget, 'id'>) => {
    const newBudget: Budget = {
      ...budgetData,
      id: 'bud-' + Date.now(),
    };
    setBudgets(prev => [...prev, newBudget]);
  };

  const handleExport = () => {
    const data = { accounts, transactions, obligations, savingsGoals, budgets, balanceBuffer };
    const blob = new Blob([JSON.stringify(data, null, 2)], { type: 'application/json' });
    const url = URL.createObjectURL(blob);
    const link = document.createElement('a');
    link.href = url;
    link.download = `hesabyar_salon_backup_${new Date().toISOString().slice(0, 10)}.json`;
    link.click();
  };

  const handleImport = (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    const reader = new FileReader();
    reader.onload = (event) => {
      try {
        const json = JSON.parse(event.target?.result as string);
        if (json.accounts) setAccounts(json.accounts);
        if (json.transactions) setTransactions(json.transactions);
        if (json.obligations) setObligations(json.obligations);
        if (json.savingsGoals) setSavingsGoals(json.savingsGoals);
        if (json.budgets) setBudgets(json.budgets);
        if (json.balanceBuffer) setBalanceBuffer(json.balanceBuffer);
        alert('اطلاعات با موفقیت بازیابی شد.');
      } catch (err) {
        alert('خطا در خواندن فایل پشتیبان.');
      }
    };
    reader.readAsText(file);
  };

  const handleClear = () => {
    if (confirm('آیا از پاکسازی تمام اطلاعات اطمینان دارید؟')) {
      localStorage.clear();
      setAccounts(initialAccounts);
      setTransactions(initialTransactions);
      setObligations(initialObligations);
      setSavingsGoals(initialSavingsGoals);
      setBudgets(initialBudgets);
      setBalanceBuffer(3500000);
    }
  };

  return (
    <div className="min-h-screen bg-slate-50 dark:bg-slate-950 text-slate-900 dark:text-slate-100 flex flex-col transition-colors">
      
      {/* Top Navbar */}
      <Navbar
        language={language}
        setLanguage={setLanguage}
        currency={currency}
        setCurrency={setCurrency}
        darkMode={darkMode}
        setDarkMode={setDarkMode}
        onOpenAI={() => setIsAIModalOpen(true)}
      />

      {/* Main Content Layout */}
      <div className="max-w-7xl mx-auto w-full px-4 sm:px-6 lg:px-8 py-6 flex-1 flex flex-col lg:flex-row gap-6">
        
        {/* Sidebar Navigation */}
        <Sidebar
          currentTab={currentTab}
          setCurrentTab={setCurrentTab}
          language={language}
        />

        {/* Tab Content Area */}
        <main className="flex-1 min-w-0">
          {currentTab === 'dashboard' && (
            <DashboardView
              transactions={transactions}
              accounts={accounts}
              debts={[]}
              categories={categories}
              currency={currency}
              language={language}
              onOpenAddTx={() => { setEditingTransaction(null); setIsTxModalOpen(true); }}
              onOpenTransfer={() => { setEditingTransaction(null); setIsTxModalOpen(true); }}
              onNavigate={setCurrentTab}
            />
          )}

          {currentTab === 'transactions' && (
            <TransactionsView
              transactions={transactions}
              accounts={accounts}
              categories={categories}
              currency={currency}
              language={language}
              onOpenAdd={() => { setEditingTransaction(null); setIsTxModalOpen(true); }}
              onEdit={(tx) => { setEditingTransaction(tx); setIsTxModalOpen(true); }}
              onDelete={handleDeleteTransaction}
            />
          )}

          {currentTab === 'accounts' && (
            <AccountsView
              accounts={accounts}
              currency={currency}
              language={language}
              onOpenAddAccount={() => setIsAccountModalOpen(true)}
              onOpenTransfer={() => { setEditingTransaction(null); setIsTxModalOpen(true); }}
            />
          )}

          {currentTab === 'salonDebts' && (
            <SalonObligationsView
              obligations={obligations}
              savingsGoals={savingsGoals}
              currency={currency}
              language={language}
              onSaveObligation={handleSaveObligation}
              onDeleteObligation={handleDeleteObligation}
              onNightlyClosing={handleNightlyClosing}
              balanceBuffer={balanceBuffer}
            />
          )}

          {currentTab === 'budgets' && (
            <BudgetsView
              budgets={budgets}
              categories={categories}
              transactions={transactions}
              currency={currency}
              language={language}
              onOpenAdd={() => setIsBudgetModalOpen(true)}
            />
          )}

          {currentTab === 'reports' && (
            <ReportsView
              transactions={transactions}
              categories={categories}
              currency={currency}
              language={language}
            />
          )}

          {currentTab === 'settings' && (
            <SettingsView
              language={language}
              setLanguage={setLanguage}
              currency={currency}
              setCurrency={setCurrency}
              darkMode={darkMode}
              setDarkMode={setDarkMode}
              onExport={handleExport}
              onImport={handleImport}
              onClear={handleClear}
            />
          )}
        </main>

      </div>

      {/* Modals */}
      <TransactionModal
        isOpen={isTxModalOpen}
        onClose={() => { setIsTxModalOpen(false); setEditingTransaction(null); }}
        onSave={handleSaveTransaction}
        accounts={accounts}
        categories={categories}
        currency={currency}
        language={language}
        editingTransaction={editingTransaction}
      />

      <AccountModal
        isOpen={isAccountModalOpen}
        onClose={() => setIsAccountModalOpen(false)}
        onSave={handleSaveAccount}
        currency={currency}
        language={language}
      />

      <BudgetModal
        isOpen={isBudgetModalOpen}
        onClose={() => setIsBudgetModalOpen(false)}
        onSave={handleSaveBudget}
        categories={categories}
        currency={currency}
        language={language}
      />

      <AIAdvisorModal
        isOpen={isAIModalOpen}
        onClose={() => setIsAIModalOpen(false)}
        transactions={transactions}
        accounts={accounts}
        categories={categories}
        currency={currency}
        language={language}
      />

    </div>
  );
}
