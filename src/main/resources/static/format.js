// Display formatting, kept apart from app.js so test.html can load it on its own.

// "-1234567.50" -> "-1,234,567.50" using string operations only.
function formatAmount(amount) {
  const negative = amount.startsWith('-');
  const digits = negative ? amount.slice(1) : amount;
  const [whole, fraction] = digits.split('.');
  const withCommas = whole.replace(/\B(?=(\d{3})+(?!\d))/g, ',');
  return (negative ? '-' : '') + withCommas + (fraction !== undefined ? '.' + fraction : '');
}
