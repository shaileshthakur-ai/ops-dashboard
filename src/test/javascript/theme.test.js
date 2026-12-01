const { loadApp } = require('./setup/loadApp');

const STORAGE_KEY = 'ops-dashboard.theme';

const toggle = (document) => document.getElementById('theme-toggle');
const htmlTheme = (document) => document.documentElement.getAttribute('data-theme');

beforeEach(() => {
  window.localStorage.clear();
});

afterEach(() => {
  jest.restoreAllMocks();
  delete window.matchMedia;
});

describe('theme toggle markup (AC-1)', () => {
  test('is a button with id theme-toggle inside the header', async () => {
    const { document } = await loadApp();
    const el = toggle(document);
    expect(el).not.toBeNull();
    expect(el.tagName).toBe('BUTTON');
    expect(document.querySelector('#app-header #theme-toggle')).toBe(el);
  });
});

describe('theme default and labels (AC-1, AC-4)', () => {
  test('with nothing stored the page is dark and the label offers light', async () => {
    const { document } = await loadApp();
    expect(htmlTheme(document)).toBe('dark');
    expect(toggle(document).textContent).toBe('Switch to light theme');
  });

  test('a click flips dark to light, and the label names the theme you will get', async () => {
    const { document } = await loadApp();
    toggle(document).click();
    expect(htmlTheme(document)).toBe('light');
    expect(toggle(document).textContent).toBe('Switch to dark theme');
  });

  test('a second click flips back to dark', async () => {
    const { document } = await loadApp();
    toggle(document).click();
    toggle(document).click();
    expect(htmlTheme(document)).toBe('dark');
    expect(toggle(document).textContent).toBe('Switch to light theme');
  });

  test('aria-label matches the visible label', async () => {
    const { document } = await loadApp();
    expect(toggle(document).getAttribute('aria-label')).toBe('Switch to light theme');
    toggle(document).click();
    expect(toggle(document).getAttribute('aria-label')).toBe('Switch to dark theme');
  });
});

describe('theme default ignores the OS setting (AC-4)', () => {
  test('a system preference for light does not change the default', async () => {
    window.matchMedia = jest.fn().mockImplementation((query) => ({
      matches: query.includes('light'),
      media: query,
      onchange: null,
      addListener() {},
      removeListener() {},
      addEventListener() {},
      removeEventListener() {},
      dispatchEvent() { return false; }
    }));
    const { document } = await loadApp();
    expect(htmlTheme(document)).toBe('dark');
    expect(toggle(document).textContent).toBe('Switch to light theme');
  });
});

describe('theme persistence (AC-3)', () => {
  test('a click stores the choice under ops-dashboard.theme', async () => {
    const { document } = await loadApp();
    toggle(document).click();
    expect(window.localStorage.getItem(STORAGE_KEY)).toBe('light');
    toggle(document).click();
    expect(window.localStorage.getItem(STORAGE_KEY)).toBe('dark');
  });

  test('a stored choice is restored on load', async () => {
    window.localStorage.setItem(STORAGE_KEY, 'light');
    const { document } = await loadApp();
    expect(htmlTheme(document)).toBe('light');
    expect(toggle(document).textContent).toBe('Switch to dark theme');
  });
});

describe('theme robustness', () => {
  test('an unrecognised stored value falls back to dark', async () => {
    window.localStorage.setItem(STORAGE_KEY, 'blue');
    const { document } = await loadApp();
    expect(htmlTheme(document)).toBe('dark');
  });

  test('unavailable storage does not break the page, and the toggle still works for the session', async () => {
    jest.spyOn(Storage.prototype, 'getItem').mockImplementation(() => { throw new Error('blocked'); });
    jest.spyOn(Storage.prototype, 'setItem').mockImplementation(() => { throw new Error('blocked'); });
    const { document } = await loadApp();
    expect(htmlTheme(document)).toBe('dark');
    expect(document.querySelector('#kpi-orders .kpi-value').textContent).toBe('624');
    toggle(document).click();
    expect(htmlTheme(document)).toBe('light');
  });
});

describe('theme does not change data loading', () => {
  test('loading makes the six API calls and clicking the toggle makes none', async () => {
    const { document, api } = await loadApp();
    const paths = api.calls.map((c) => c.path).sort();
    expect(paths).toEqual([
      '/api/deliveries/late',
      '/api/deliveries/on-time',
      '/api/health',
      '/api/kpis',
      '/api/tickets/by-category',
      '/api/vendors'
    ]);
    const before = api.calls.length;
    toggle(document).click();
    expect(api.calls.length).toBe(before);
  });
});
