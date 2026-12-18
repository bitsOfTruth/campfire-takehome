// Fetches the income statement from the server and shows it.
// The server does all the maths. Amounts are strings like "-1234.50";
// we never convert them to numbers, only add commas by string handling.

const form = document.getElementById('form');
const statusEl = document.getElementById('status');
const resultEl = document.getElementById('result');

form.addEventListener('submit', (event) => {
  event.preventDefault(); // stop the browser reloading the page
  load(document.getElementById('start').value, document.getElementById('end').value);
});

async function load(start, end) {
  resultEl.replaceChildren(); // clear old results so nothing stale stays visible
  statusEl.className = '';
  statusEl.textContent = 'Loading...';
  try {
    const url = '/income-statement?start=' + encodeURIComponent(start) +
                '&end=' + encodeURIComponent(end);
    const response = await fetch(url);
    if (!response.ok) {
      throw new Error(await errorText(response));
    }
    render(await response.json());
    statusEl.textContent = '';
  } catch (err) {
    statusEl.className = 'error';
    statusEl.textContent = 'Error: ' + err.message;
  }
}

// Error body may be plain text or JSON (e.g. {"message": "..."}); show something either way.
async function errorText(response) {
  const body = (await response.text()).trim();
  try {
    const json = JSON.parse(body);
    if (typeof json === 'string') return json;
    if (json && (json.message || json.error)) return json.message || json.error;
  } catch (e) { /* not JSON, use the raw text */ }
  return body || ('HTTP ' + response.status);
}

// Small helper: make an element with optional text and CSS class.
// textContent is used so server text can never be interpreted as HTML.
function el(tag, text, className) {
  const e = document.createElement(tag);
  if (text !== undefined) e.textContent = text;
  if (className) e.className = className;
  return e;
}

function row(className, cells) {
  const tr = el('tr', undefined, className);
  cells.forEach((c) => tr.appendChild(c));
  return tr;
}

function amountCell(amount) {
  return el('td', formatAmount(amount), 'amt' + (amount.startsWith('-') ? ' neg' : ''));
}

// Heading row for a section
function heading(tbody, title) {
  const th = el('th', title);
  th.colSpan = 3;
  tbody.appendChild(row('section', [th]));
}

// A row with a label and one amount (totals, gross profit, etc.)
function summary(tbody, label, amount, className) {
  const labelCell = el('td', label);
  labelCell.colSpan = 2;
  tbody.appendChild(row(className, [labelCell, amountCell(amount)]));
}

// Heading, one row per line (zero amounts included), then the total
function section(tbody, title, data, totalLabel) {
  heading(tbody, title);
  data.lines.forEach((line) => {
    tbody.appendChild(row('', [el('td', line.account, 'acct'), el('td', line.name), amountCell(line.amount)]));
  });
  summary(tbody, totalLabel, data.total, 'total');
}

function render(s) {
  const tbody = el('tbody');

  section(tbody, 'Revenue', s.revenue, 'Total revenue');
  section(tbody, 'Cost of goods sold', s.costOfGoodsSold, 'Total cost of goods sold');
  summary(tbody, 'Gross profit', s.grossProfit, 'total');
  section(tbody, 'Operating expenses', s.operatingExpenses, 'Total operating expenses');
  summary(tbody, 'Operating income', s.operatingIncome, 'total');
  section(tbody, 'Other income', s.otherIncome, 'Total other income');
  summary(tbody, 'Net income', s.netIncome, 'grand');

  const table = el('table');
  table.appendChild(tbody);

  resultEl.replaceChildren(
    el('h2', s.company),
    el('p', 'Currency: ' + s.currency + ' | Period: ' + s.start + ' to ' + s.end),
    table
  );
}
