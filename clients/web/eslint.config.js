import js from '@eslint/js';
import reactX from 'eslint-plugin-react-x';
import reactHooks from 'eslint-plugin-react-hooks';
import sonarjs from 'eslint-plugin-sonarjs';
import tseslint from 'typescript-eslint';
import unicorn from 'eslint-plugin-unicorn';

// Complexity limits: see AGENTS.md. A limit is raised only with the human's OK.
const limits = {
  complexity: ['error', 8],
  'max-depth': ['error', 3],
  'max-params': ['error', 4],
  'max-statements': ['error', 15],
  'max-nested-callbacks': ['error', 3],
  'func-style': ['error', 'declaration'],
  'max-lines-per-function': ['error', { max: 30, skipBlankLines: true, skipComments: true }],
  'id-length': ['error', { min: 2, exceptions: ['x', 'y', 'i', '_'], properties: 'never' }],
};

export default tseslint.config(
  { ignores: ['dist', 'node_modules', 'coverage'] },
  js.configs.recommended,
  ...tseslint.configs.recommended,
  {
    // The classic hooks rules only; the React Compiler rules in the plugin's
    // `recommended` preset (refs, immutability, set-state-in-effect) are not on.
    plugins: { 'react-hooks': reactHooks },
    rules: {
      'react-hooks/rules-of-hooks': 'error',
      'react-hooks/exhaustive-deps': 'error',
    },
  },
  { files: ['**/*.{ts,tsx}'], rules: { ...limits, 'no-nested-ternary': 'error' } },
  {
    // Typed linting: rules that need type information.
    files: ['**/*.{ts,tsx}'],
    languageOptions: {
      parserOptions: {
        projectService: true,
        tsconfigRootDir: import.meta.dirname,
      },
    },
    rules: {
      '@typescript-eslint/switch-exhaustiveness-check': 'error',
      '@typescript-eslint/prefer-readonly': 'error',
    },
  },
  {
    files: ['**/*.{ts,tsx}'],
    rules: {
      ...limits,
      'id-denylist': ['error', 'data', 'res', 'obj', 'tmp', 'val', 'cb', 'fn', 'msg', 'ev'],
    },
  },
  {
    // Epic #615: no Array.prototype.reduce; a loop or a named step says what
    // accumulates. Only this rule of the plugin is on.
    plugins: { unicorn },
    rules: {
      'unicorn/no-array-reduce': 'error',
      'unicorn/no-array-callback-reference': 'error',
    },
  },
  {
    // Duplicated function bodies: extract the shared code, or rename one of
    // the two when they only look alike (epic #615). Only this rule of the
    // plugin's `recommended` preset is on.
    plugins: { sonarjs },
    rules: { 'sonarjs/no-identical-functions': 'error' },
  },
  {
    // Only this rule of eslint-plugin-react-x (eslint-plugin-react does not
    // support ESLint 10).
    plugins: { 'react-x': reactX },
    rules: { 'react-x/no-array-index-key': 'error' },
  },
  {
    files: ['**/*.{ts,tsx}'],
    rules: {
      ...limits,
      'id-denylist': ['error', 'data', 'res', 'obj', 'tmp', 'val', 'cb', 'fn', 'msg', 'ev'],
    },
  },
  {
    // The route table composes screens, and a view may use another view; every
    // other module importing a view would make shared code live in a screen.
    ignores: ['src/views/**', 'src/routes.tsx'],
    rules: {
      'no-restricted-imports': [
        'error',
        {
          patterns: [
            {
              group: ['**/views/*View', '**/views/*View.tsx'],
              message:
                'Shared code does not belong in a view; move it to a shared module (for example resources/) and import it from the view.',
            },
          ],
        },
      ],
    },
  },
  { files: ['**/*.{ts,tsx}'], rules: limits },
  {
    files: ['**/*.{ts,tsx}'],
    ignores: ['**/*.test.{ts,tsx}', 'src/test/**'],
    rules: {
      'no-restricted-syntax': [
        'error',
        {
          selector: 'TSAsExpression > TSTypeLiteral, TSAsExpression > TSUnionType > TSTypeLiteral',
          message:
            'No inline cast to an object type: read the field through a typed reader (resources/fields.ts, log/results.ts).',
        },
        {
          selector: "CallExpression > MemberExpression.callee[property.name='forEach']",
          message: 'No .forEach (epic #615): use a for...of loop.',
        },
      ],
    },
  },
  {
    files: ['**/*.test.{ts,tsx}', 'src/test/**'],
    rules: {
      'max-lines-per-function': ['error', { max: 400, skipBlankLines: true, skipComments: true }],
    },
  },
);
