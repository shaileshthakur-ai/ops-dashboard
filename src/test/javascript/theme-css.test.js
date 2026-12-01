/*
 * Static checks for the theme. jsdom does not compute CSS custom properties or load
 * style.css, so these read the files as text. Visual checking is done in a browser.
 */
const fs = require('fs');
const path = require('path');

const STATIC_DIR = path.resolve(__dirname, '../../main/resources/static');
const css = fs.readFileSync(path.join(STATIC_DIR, 'style.css'), 'utf8').replace(/\/\*[\s\S]*?\*\//g, '');
const js = fs.readFileSync(path.join(STATIC_DIR, 'app.js'), 'utf8');

// Dark is the bare :root default; light is the explicit override.
const DARK_BLOCK = /(?:^|\n)\s*:root\s*\{([^}]*)\}/;
const LIGHT_BLOCK = /:root\[data-theme="light"\]\s*\{([^}]*)\}/;
const VARIABLE_BLOCKS = /:root(?:\[data-theme="light"\])?\s*\{[^}]*\}/g;

function declarations(block) {
  const vars = {};
  const re = /(--[\w-]+)\s*:\s*([^;]+);/g;
  let m;
  while ((m = re.exec(block)) !== null) {
    vars[m[1]] = m[2].trim();
  }
  return vars;
}

function blockVars(regex) {
  return declarations(regex.exec(css)[1]);
}

function ruleBody(selector) {
  const escaped = selector.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
  const m = css.match(new RegExp(escaped + '\\s*\\{([^}]*)\\}'));
  if (!m) {
    throw new Error('no rule for ' + selector);
  }
  return m[1];
}

function luminance(hex) {
  const n = parseInt(hex.slice(1), 16);
  const [r, g, b] = [(n >> 16) & 255, (n >> 8) & 255, n & 255].map((c) => {
    const s = c / 255;
    return s <= 0.03928 ? s / 12.92 : Math.pow((s + 0.055) / 1.055, 2.4);
  });
  return 0.2126 * r + 0.7152 * g + 0.0722 * b;
}

function contrast(a, b) {
  const [hi, lo] = [luminance(a), luminance(b)].sort((x, y) => y - x);
  return (hi + 0.05) / (lo + 0.05);
}

describe('style.css: colours live in variables (AC-2)', () => {
  test('dark is the bare :root default and light is the explicit override', () => {
    expect(DARK_BLOCK.test(css)).toBe(true);
    expect(LIGHT_BLOCK.test(css)).toBe(true);
  });

  test('both blocks define the same variables', () => {
    const dark = Object.keys(blockVars(DARK_BLOCK)).sort();
    const light = Object.keys(blockVars(LIGHT_BLOCK)).sort();
    expect(dark.length).toBeGreaterThan(10);
    expect(light).toEqual(dark);
  });

  test('no colour literal appears outside the variable blocks', () => {
    const outside = css.replace(VARIABLE_BLOCKS, '');
    const values = [];
    const re = /[\w-]+\s*:\s*([^;{}]+);/g;
    let m;
    while ((m = re.exec(outside)) !== null) {
      values.push(m[1]);
    }
    const literal = /#[0-9a-fA-F]{3,8}\b|\brgba?\(|\bhsla?\(/;
    expect(values.filter((v) => literal.test(v))).toEqual([]);
  });

  test('chart fills and label colours come from variables', () => {
    expect(ruleBody('.chart-svg .bar')).toMatch(/fill:\s*var\(--/);
    expect(ruleBody('.chart-svg .bar.warn')).toMatch(/fill:\s*var\(--/);
    expect(ruleBody('.chart-svg .bar-label')).toMatch(/fill:\s*var\(--/);
    expect(ruleBody('.chart-svg .bar-value')).toMatch(/fill:\s*var\(--/);
  });
});

describe('chart contrast in both themes (AC-2)', () => {
  for (const [name, regex] of [['dark', DARK_BLOCK], ['light', LIGHT_BLOCK]]) {
    test(`${name}: chart labels and values read against the card background (4.5:1)`, () => {
      const vars = blockVars(regex);
      for (const token of ['--bar-label', '--bar-value']) {
        expect(vars[token]).toMatch(/^#[0-9a-fA-F]{6}$/);
        expect(contrast(vars[token], vars['--card'])).toBeGreaterThanOrEqual(4.5);
      }
    });

    test(`${name}: bars stand out from the card background (3:1)`, () => {
      const vars = blockVars(regex);
      for (const token of ['--bar', '--bar-warn']) {
        expect(vars[token]).toMatch(/^#[0-9a-fA-F]{6}$/);
        expect(contrast(vars[token], vars['--card'])).toBeGreaterThanOrEqual(3);
      }
    });
  }
});

describe('text and surface contrast in both themes (AC-2)', () => {
  const TEXT_PAIRS = [
    ['--text', '--bg'],
    ['--text', '--card'],
    ['--muted', '--bg'],
    ['--muted', '--card'],
    ['--heading', '--card'],
    ['--accent-text', '--accent'],
    ['--error', '--card'],
    ['--renewal-text', '--renewal-bg']
  ];

  for (const [name, regex] of [['dark', DARK_BLOCK], ['light', LIGHT_BLOCK]]) {
    test(`${name}: text reads against its background (4.5:1)`, () => {
      const vars = blockVars(regex);
      for (const [fg, bg] of TEXT_PAIRS) {
        expect(contrast(vars[fg], vars[bg])).toBeGreaterThanOrEqual(4.5);
      }
    });
  }
});

describe('app.js holds no colours (AC-2)', () => {
  test('no hex, rgb or hsl literal in the script', () => {
    expect(js).not.toMatch(/#[0-9a-fA-F]{6}\b|#[0-9a-fA-F]{3}\b|\brgba?\(|\bhsla?\(/);
  });
});
