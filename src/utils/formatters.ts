import { Currency } from '../types';

export const formatCurrency = (amount: number, currency: Currency = 'IRT'): string => {
  if (isNaN(amount)) amount = 0;
  
  if (currency === 'USD') {
    return new Intl.NumberFormat('en-US', { style: 'currency', currency: 'USD', maximumFractionDigits: 2 }).format(amount);
  }
  if (currency === 'EUR') {
    return new Intl.NumberFormat('de-DE', { style: 'currency', currency: 'EUR', maximumFractionDigits: 2 }).format(amount);
  }
  
  const formatted = new Intl.NumberFormat('fa-IR').format(amount);
  const curSymbol = currency === 'IRT' ? 'تومان' : 'ریال';
  return `${formatted} ${curSymbol}`;
};

export const parseNumber = (val: string): number => {
  const cleaned = val.replace(/[^0-9.-]+/g, '');
  const num = parseFloat(cleaned);
  return isNaN(num) ? 0 : num;
};
