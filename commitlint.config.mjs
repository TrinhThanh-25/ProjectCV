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
        'shared', 'platform', 'user', 'media', 'shop', 'catalog', 'inventory', 'promotion', 'cart',
        'order', 'payment', 'review', 'engagement', 'recommendation', 'notification', 'storefront', 'demo',
        // Non-module scopes: Dependabot and release-please
        'deps', 'main',
      ],
    ],
    'subject-case': [0],
    'body-max-line-length': [0],
  },
};
