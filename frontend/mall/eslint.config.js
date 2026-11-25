import js from '@eslint/js'
import pluginVue from 'eslint-plugin-vue'
import globals from 'globals'

/**
 * ESLint 扁平配置。
 *
 * 目标不是把风格问题全部拦下（那是 Prettier 的事），而是拦住真正的错误：
 * 未使用的变量、未定义的引用、Vue 模板里的结构性问题。
 * 一期只把这些作为 warning 输出，不阻断构建与提交。
 */
export default [
  {
    ignores: ['dist/**', 'node_modules/**', 'coverage/**']
  },
  js.configs.recommended,
  ...pluginVue.configs['flat/recommended'],
  {
    languageOptions: {
      ecmaVersion: 'latest',
      sourceType: 'module',
      globals: {
        ...globals.browser,
        ...globals.es2021
      }
    },
    rules: {
      // 后端返回的字段名经常与前端局部变量同名，抛错代价大于收益
      'no-unused-vars': ['warn', { argsIgnorePattern: '^_', caughtErrors: 'none' }],
      'no-console': ['warn', { allow: ['warn', 'error'] }],
      // Vue 模板里的多属性换行交给 Prettier
      'vue/max-attributes-per-line': 'off',
      'vue/singleline-html-element-content-newline': 'off',
      'vue/multiline-html-element-content-newline': 'off',
      'vue/html-self-closing': 'off',
      'vue/attributes-order': 'off',
      // views 是路由级组件，不存在全局注册重名风险
      'vue/multi-word-component-names': 'off'
    }
  }
]
