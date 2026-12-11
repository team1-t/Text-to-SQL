import { defineConfig } from 'orval';

export default defineConfig({
  backend: {
    input: '../docs/api/backend.openapi.yaml',
    output: {
      target: './src/shared/api/generated/backend.ts',
      client: 'angular-query',
      httpClient: 'angular',
      urlEncodeParameters: true,
      override: {
        operations: {
          list: { operationName: () => 'listChats' },
          create: { operationName: () => 'createChat' },
          history: { operationName: () => 'getChatHistory' },
          block: { operationName: () => 'blockUser' },
        },
      },
    },
  },
});
