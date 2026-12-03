// The system stores plain amounts. Change the currency here if the dorm is not in euros.
const CURRENCY = 'EUR'

export const money = (n: number): string =>
  new Intl.NumberFormat('en-IE', { style: 'currency', currency: CURRENCY }).format(n)