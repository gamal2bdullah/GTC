/**
 * Test harness: concatenates the Apps Script sources into one scope (exactly as
 * the Apps Script runtime does) and exposes a request helper.
 */

const fs = require('fs');
const path = require('path');
const vm = require('vm');
const { installRuntime, buildIsolatedContext } = require('./runtime');

const SRC_DIR = path.join(__dirname, '..', 'src');

const FILE_ORDER = [
  '00_Config.gs',
  '01_Errors.gs',
  '02_Util.gs',
  '03_Repository.gs',
  '04_AuthService.gs',
  '05_Api.gs',
  '06_Admin.gs',
  '07_Setup.gs'
];

function loadBackend() {
  const env = installRuntime();

  // The backend runs in an ISOLATED context that contains only what Apps Script
  // actually provides. It must not see Node's crypto, Buffer, process, require
  // or timers, because reaching for one of those would pass here and throw on a
  // real deployment — which is exactly how crypto.getRandomValues got shipped
  // and broke SETUP_install.
  const context = buildIsolatedContext(env);

  // GTC_BUNDLE=1 runs the tests against dist/Code.gs (the single-file bundle)
  // instead of the modular sources, so the shipped artifact is what gets tested.
  if (process.env.GTC_BUNDLE === '1') {
    const bundle = path.join(__dirname, '..', 'dist', 'Code.gs');
    if (!fs.existsSync(bundle)) {
      throw new Error('dist/Code.gs is missing — run `node build.js` first');
    }
    vm.runInContext(fs.readFileSync(bundle, 'utf8'), context, { filename: 'Code.gs' });
    // Give the test runner its console back; backend logs stay captured in env.log.
    global.console = env.realConsole;
    env.context = context;
    return env;
  }

  for (const file of FILE_ORDER) {
    const full = path.join(SRC_DIR, file);
    if (!fs.existsSync(full)) {
      throw new Error(`missing backend source: ${file}`);
    }
    const code = fs.readFileSync(full, 'utf8');
    // Apps Script concatenates every .gs into a single global scope. Runs of the
    // same context model that: one shared global object, no modules.
    vm.runInContext(code, context, { filename: file });
  }
  // Give the test runner its console back; backend logs stay captured in env.log.
  global.console = env.realConsole;
  env.context = context;
  return env;
}

/**
 * Reads a binding from the isolated backend context (function, object or value).
 */
function backendBinding(name) {
  return global.__gtcContext ? global.__gtcContext[name] : undefined;
}

/**
 * Builds a minimal Apps Script event object.
 */
function makeEvent(body, options = {}) {
  return {
    parameter: options.parameter || {},
    postData: {
      contents: typeof body === 'string' ? body : JSON.stringify(body),
      type: 'application/json'
    }
  };
}

/**
 * Calls doPost and returns the parsed JSON envelope.
 */
function callApi(body, options = {}) {
  const event = makeEvent(body, options);
  const ctx = global.__gtcContext;
  if (!ctx) {
    throw new Error('backend not loaded — call loadBackend() first');
  }
  const output = ctx.doPost(event);
  return JSON.parse(output.getContent());
}

/**
 * Invokes an admin/setup function inside the isolated context. Tests use this
 * instead of grabbing `global.X`, so they exercise the same scope the platform
 * would.
 */
function callBackend(name, ...args) {
  const ctx = global.__gtcContext;
  if (!ctx) {
    throw new Error('backend not loaded — call loadBackend() first');
  }
  const fn = ctx[name];
  if (typeof fn !== 'function') {
    throw new Error(`backend function not found in context: ${name}`);
  }
  return fn.apply(null, args);
}

module.exports = { loadBackend, callApi, callBackend, backendBinding, makeEvent, FILE_ORDER };
