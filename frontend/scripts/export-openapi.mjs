import { writeFile } from 'node:fs/promises';
import { parse } from 'yaml';

const endpoint = process.env.OPENAPI_URL ?? 'http://localhost:8081/v3/api-docs.yaml';
const output = new URL('../../docs/api/backend.openapi.yaml', import.meta.url);

try {
  const response = await fetch(endpoint, { signal: AbortSignal.timeout(15_000) });
  if (!response.ok) {
    throw new Error(`HTTP ${response.status}`);
  }

  const yaml = await response.text();
  const document = parse(yaml);
  if (typeof document?.openapi !== 'string' || !document.paths) {
    throw new Error('В ответе нет спецификации OpenAPI с описанием маршрутов.');
  }

  await writeFile(output, yaml, 'utf8');
  console.log('OpenAPI сохранён в docs/api/backend.openapi.yaml');
} catch (error) {
  console.error(`Не удалось выгрузить OpenAPI из ${endpoint}. ${error.cause?.message ?? error.message}`);
  process.exitCode = 1;
}
