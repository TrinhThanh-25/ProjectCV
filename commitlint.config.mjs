// Conventional Commits with the module as scope (git.md#commits-and-pr-titles).
export default {
  extends: ['@commitlint/config-conventional'],
  rules: {
    'type-enum': [2, 'always', ['feat', 'fix', 'refactor', 'perf', 'test', 'docs', 'build', 'ci', 'chore']],
    'scope-enum': [
      2,
      'always',
      [
        // Application modules (architecture.md#modules)
        'shared', 'platform', 'identity', 'user', 'media', 'shop', 'catalog', 'inventory', 'promotion', 'cart',
        'order', 'payment', 'review', 'engagement', 'recommendation', 'notification', 'storefront', 'demo',
        // Non-module scopes for bot titles: Dependabot and release-please (ADR-0023)
        'deps', 'main',
      ],
    ],
    'subject-case': [0],
    'body-max-line-length': [0],
  },
};
