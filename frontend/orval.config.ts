import { defineConfig } from 'orval';

export default defineConfig({
  backend: {
    input: {
      target: '../docs/api/backend-api.yaml',
      // Для SSE нужен потоковый клиент. Angular Query ожидает один ответ.
      filters: { mode: 'exclude', operationIds: ['streamRunEvents'] },
    },
    output: {
      baseUrl: { getBaseUrlFromSpecification: true },
      target: './src/shared/api/generated/backend.ts',
      client: 'angular-query',
      httpClient: 'angular',
      urlEncodeParameters: true,
    },
  },
});
