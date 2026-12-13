// JSON-lines MCP bridge for sessions where registered MCP tools are not injected.
import { readFile } from 'node:fs/promises';
import { fileURLToPath, pathToFileURL } from 'node:url';
import { resolve, dirname, join } from 'node:path';
import readline from 'node:readline';

const root = resolve(dirname(fileURLToPath(import.meta.url)), '../../../..');
const local = join(root, '.agents/private/web-ui-test');
const config = JSON.parse(await readFile(join(local, 'accounts.json'), 'utf8'));
const runtime = join(local, 'runtime/node_modules');
const { Client } = await import(pathToFileURL(join(runtime, '@modelcontextprotocol/sdk/dist/esm/client/index.js')));
const { StdioClientTransport } = await import(pathToFileURL(join(runtime, '@modelcontextprotocol/sdk/dist/esm/client/stdio.js')));
const allowed = new Set(['browser_navigate', 'browser_snapshot', 'browser_click', 'browser_fill_form', 'browser_type',
  'browser_press_key', 'browser_select_option', 'browser_wait_for', 'browser_resize', 'browser_tabs', 'browser_take_screenshot',
  'browser_console_messages', 'browser_network_requests', 'browser_find', 'browser_close', 'browser_handle_dialog', 'browser_file_upload']);
const secrets = Object.values(config.accounts).map(a => a.password);
const redact = value => {
  let text = JSON.stringify(value);
  for (const secret of secrets) text = text.split(secret).join('[REDACTED]');
  return text.replace(/Bearer\s+[^\s"\\]+/gi, 'Bearer [REDACTED]');
};
const client = new Client({ name: 'web-ui-tester', version: '1.0.0' });
const transport = new StdioClientTransport({ command: process.execPath,
  args: [join(runtime, '@playwright/mcp/cli.js'), '--headless', '--isolated', '--browser', 'chrome', '--output-dir', join(local, 'mcp-output')], cwd: root, stderr: 'pipe' });
let input;
let activeUrl = '';
try {
  await client.connect(transport);
  // Attach stdin only after connection: otherwise piped commands can be lost
  // while waiting for the MCP handshake before the iterator is listening.
  input = readline.createInterface({ input: process.stdin });
  process.stdout.write(JSON.stringify({ ready: true, message: 'MCP connected; no application navigation performed.' }) + '\n');
  for await (const line of input) {
    try {
      const command = JSON.parse(line);
      if (command.action === 'close') break;
      if (command.action === 'tools') {
        const result = await client.listTools();
        process.stdout.write(redact(result.tools.filter(t => allowed.has(t.name))) + '\n');
        continue;
      }
      if (command.action === 'login_fields') {
        // Snapshot the active tab: never trust a stale origin from a previous tab.
        const snapshot = await client.callTool({ name: 'browser_snapshot', arguments: {} });
        const text = snapshot.content.filter(c => c.type === 'text').map(c => c.text).join('\n');
        activeUrl = text.match(/Page URL:\s*(https?:\/\/[^\s]+)/)?.[1] || '';
        if (!activeUrl || !config.allowedOrigins.includes(new URL(activeUrl).origin)) throw new Error('Login origin is not allowlisted.');
        const account = config.accounts[command.account];
        if (!account) throw new Error('Unknown test account alias.');
        const result = await client.callTool({ name: 'browser_fill_form', arguments: { fields: [
          { name: 'Test username', target: command.usernameTarget, type: 'textbox', value: account.username },
          { name: 'Test password', target: command.passwordTarget, type: 'textbox', value: account.password },
        ] } });
        process.stdout.write(redact(result) + '\n');
        continue;
      }
      if (command.action !== 'call' || !allowed.has(command.name)) throw new Error('Only allowlisted UI MCP tools are supported; no evaluate/run_code/API calls.');
      const args = command.arguments || {};
      if (args.url && !config.allowedOrigins.includes(new URL(args.url).origin)) throw new Error('Navigation origin is not allowlisted.');
      const result = await client.callTool({ name: command.name, arguments: args });
      // Do not dump screenshot bytes to terminal. Files are returned as resource paths.
      const content = result.content?.filter(c => c.type !== 'image' && c.type !== 'audio');
      process.stdout.write(redact({ ...result, content }) + '\n');
    } catch (error) {
      process.stdout.write(redact({ error: error.message }) + '\n');
    }
  }
} finally {
  input?.close();
  try { await client.callTool({ name: 'browser_close', arguments: {} }); } catch {}
  await client.close();
  // readline/stdio handles must not leave a hidden long-running helper behind.
  process.exitCode = 0;
}
