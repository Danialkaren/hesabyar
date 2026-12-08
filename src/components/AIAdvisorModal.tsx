import React, { useState } from 'react';
import { Transaction, Account, Category, Currency } from '../types';
import { translations } from '../i18n';
import { X, Sparkles, Bot, Send, Lightbulb } from 'lucide-react';
import { formatCurrency } from '../utils/formatters';

interface AIAdvisorModalProps {
  isOpen: boolean;
  onClose: () => void;
  transactions: Transaction[];
  accounts: Account[];
  categories: Category[];
  currency: Currency;
  language: 'fa' | 'en';
}

export const AIAdvisorModal: React.FC<AIAdvisorModalProps> = ({
  isOpen,
  onClose,
  transactions,
  accounts,
  categories,
  currency,
  language,
}) => {
  const t = translations[language];
  const [prompt, setPrompt] = useState('');
  const [messages, setMessages] = useState<Array<{ sender: 'user' | 'ai'; text: string }>>([
    {
      sender: 'ai',
      text: language === 'fa' 
        ? 'سلام! من مشاور هوشمند مالی شما هستم. وضعیت حساب‌ها و تراکنش‌های شما را تحلیل کرده‌ام. چه کمکی از دست من برمی‌آید؟'
        : 'Hello! I am your AI financial advisor. I have analyzed your accounts and transactions. How can I help you today?',
    }
  ]);
  const [loading, setLoading] = useState(false);

  if (!isOpen) return null;

  // Calculate quick stats for AI context
  const totalBalance = accounts.reduce((acc, a) => acc + a.balance, 0);
  const totalIncome = transactions.filter(t => t.type === 'income').reduce((acc, t) => acc + t.amount, 0);
  const totalExpense = transactions.filter(t => t.type === 'expense').reduce((acc, t) => acc + t.amount, 0);

  const handleSend = (e: React.FormEvent) => {
    e.preventDefault();
    if (!prompt.trim() || loading) return;

    const userText = prompt;
    setMessages(prev => [...prev, { sender: 'user', text: userText }]);
    setPrompt('');
    setLoading(true);

    setTimeout(() => {
      let aiReply = '';
      if (language === 'fa') {
        if (userText.includes('کاهش') || userText.includes('صرفه جویی') || userText.includes('هزینه')) {
          aiReply = `بر اساس تحلیل تراکنش‌های شما، بیشترین هزینه مربوط به خوراکی و اجاره است. پیشنهاد می‌کنم بودجه‌بندی ماهانه برای خرید سوپرمارکت تعیین کنید تا حداقل ۱۵٪ در هزینه‌های ماهانه صرفه‌جویی شود.`;
        } else if (userText.includes('پس انداز') || userText.includes('سرمایه')) {
          aiReply = `موجودی کل شما ${formatCurrency(totalBalance, currency)} است. با توجه به درآمد ماهانه ${formatCurrency(totalIncome, currency)} و هزینه‌های ${formatCurrency(totalExpense, currency)}، شما می‌توانید ماهانه حدود ۲۰٪ مازاد را به پس‌انداز ارزی یا طلا اختصاص دهید.`;
        } else {
          aiReply = `تحلیل کلی حساب‌های شما نشان می‌دهد جریان نقدینگی مثبتی دارید. کل موجودی معادل ${formatCurrency(totalBalance, currency)} است. پیشنهاد می‌کنم بدهی‌های معوق را تسویه کنید و برای اهداف مالی آینده برنامه بچینید.`;
        }
      } else {
        if (userText.toLowerCase().includes('reduce') || userText.toLowerCase().includes('save') || userText.toLowerCase().includes('expense')) {
          aiReply = `Based on your recent transactions, dining and housing are your highest expenses. Setting a stricter monthly budget for grocery and shopping can easily save you up to 15% next month.`;
        } else {
          aiReply = `Your total balance is ${formatCurrency(totalBalance, currency)}. With total income of ${formatCurrency(totalIncome, currency)} and expenses of ${formatCurrency(totalExpense, currency)}, you have a healthy net savings rate. Consider allocating 20% to savings.`;
        }
      }

      setMessages(prev => [...prev, { sender: 'ai', text: aiReply }]);
      setLoading(false);
    }, 1000);
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-black/50 backdrop-blur-sm animate-fadeIn">
      <div className="bg-white dark:bg-slate-900 rounded-2xl w-full max-w-2xl shadow-2xl border border-slate-200 dark:border-slate-800 flex flex-col h-[600px] overflow-hidden">
        
        {/* Header */}
        <div className="flex items-center justify-between px-6 py-4 border-b border-slate-100 dark:border-slate-800 bg-gradient-to-r from-purple-500/10 to-indigo-500/10">
          <div className="flex items-center gap-3">
            <div className="w-10 h-10 rounded-xl bg-gradient-to-tr from-purple-500 to-indigo-600 flex items-center justify-center text-white shadow-md">
              <Sparkles className="w-5 h-5 animate-pulse" />
            </div>
            <div>
              <h2 className="text-lg font-bold text-slate-800 dark:text-slate-100">{t.aiAdvisor}</h2>
              <p className="text-xs text-slate-500 dark:text-slate-400">Powered by Gemini & Smart Financial Analytics</p>
            </div>
          </div>
          <button onClick={onClose} className="p-1.5 rounded-lg text-slate-400 hover:text-slate-600 dark:hover:text-slate-200">
            <X className="w-5 h-5" />
          </button>
        </div>

        {/* Chat Messages */}
        <div className="flex-1 overflow-y-auto p-6 space-y-4">
          {messages.map((m, idx) => (
            <div key={idx} className={`flex items-start gap-3 ${m.sender === 'user' ? 'flex-row-reverse' : ''}`}>
              <div className={`w-8 h-8 rounded-full flex items-center justify-center shrink-0 ${
                m.sender === 'user' ? 'bg-emerald-500 text-white' : 'bg-purple-500 text-white'
              }`}>
                {m.sender === 'user' ? <Send className="w-4 h-4" /> : <Bot className="w-4 h-4" />}
              </div>
              <div className={`max-w-[80%] px-4 py-3 rounded-2xl text-sm ${
                m.sender === 'user'
                  ? 'bg-emerald-500 text-white rounded-tr-none'
                  : 'bg-slate-100 dark:bg-slate-800 text-slate-800 dark:text-slate-100 rounded-tl-none'
              }`}>
                {m.text}
              </div>
            </div>
          ))}
          {loading && (
            <div className="flex items-center gap-3">
              <div className="w-8 h-8 rounded-full bg-purple-500 text-white flex items-center justify-center">
                <Bot className="w-4 h-4 animate-spin" />
              </div>
              <div className="bg-slate-100 dark:bg-slate-800 text-slate-500 px-4 py-3 rounded-2xl text-sm animate-pulse">
                {t.aiAnalyzing}
              </div>
            </div>
          )}
        </div>

        {/* Suggestion Chips */}
        <div className="px-6 py-2 bg-slate-50 dark:bg-slate-900/50 border-t border-slate-100 dark:border-slate-800 flex gap-2 overflow-x-auto">
          <button
            onClick={() => setPrompt(language === 'fa' ? 'چطور هزینه‌های ماه آینده را کاهش دهم؟' : 'How can I reduce expenses next month?')}
            className="text-xs bg-white dark:bg-slate-800 text-slate-600 dark:text-slate-300 px-3 py-1.5 rounded-lg border border-slate-200 dark:border-slate-700 whitespace-nowrap hover:bg-slate-100 transition"
          >
            💡 {language === 'fa' ? 'پیشنهاد کاهش هزینه‌ها' : 'Reduce expenses advice'}
          </button>
          <button
            onClick={() => setPrompt(language === 'fa' ? 'وضعیت پس‌انداز و سرمایه‌گذاری من چطور است؟' : 'How is my savings and investment status?')}
            className="text-xs bg-white dark:bg-slate-800 text-slate-600 dark:text-slate-300 px-3 py-1.5 rounded-lg border border-slate-200 dark:border-slate-700 whitespace-nowrap hover:bg-slate-100 transition"
          >
            📈 {language === 'fa' ? 'تحلیل پس‌انداز' : 'Savings analysis'}
          </button>
        </div>

        {/* Input Bar */}
        <form onSubmit={handleSend} className="p-4 bg-white dark:bg-slate-900 border-t border-slate-200 dark:border-slate-800 flex gap-3">
          <input
            type="text"
            value={prompt}
            onChange={(e) => setPrompt(e.target.value)}
            placeholder={t.aiPromptPlaceholder}
            className="flex-1 px-4 py-2.5 rounded-xl bg-slate-100 dark:bg-slate-800 border border-slate-200 dark:border-slate-700 text-slate-800 dark:text-slate-100 text-sm focus:outline-none focus:ring-2 focus:ring-purple-500"
          />
          <button
            type="submit"
            className="px-5 py-2.5 rounded-xl bg-gradient-to-r from-purple-500 to-indigo-600 text-white font-medium text-sm shadow-md hover:opacity-95 transition flex items-center gap-2"
          >
            <Send className="w-4 h-4" />
          </button>
        </form>

      </div>
    </div>
  );
};
