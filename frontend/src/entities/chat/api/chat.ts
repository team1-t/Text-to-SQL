import { Injectable, inject } from '@angular/core';
import { ChatsService, ClarificationAnswer, RefineRunRequest, RunsService } from '@app/api/generated';

@Injectable({
  providedIn: 'root',
})
export class ChatApiService {
  private readonly chatsApi = inject(ChatsService);
  private readonly runsApi = inject(RunsService);

  // Список диалогов
  listChats(limit?: number, cursor?: string) {
    return this.chatsApi.listChats(limit, cursor);
  }

  // Создать диалог
  createChat() {
    return this.chatsApi.createChat({});
  }

  // Получить один диалог
  getChat(chatId: string) {
    return this.chatsApi.getChat(chatId);
  }

  // Получить историю диалога
  listMessages(chatId: string, limit?: number, cursor?: string) {
    return this.chatsApi.listMessages(chatId, limit, cursor);
  }

  // Переименовать диалог
  renameChat(chatId: string, title: string) {
    return this.chatsApi.renameChat(chatId, { title });
  }

  // Удалить диалог
  deleteChat(chatId: string) {
    return this.chatsApi.deleteChat(chatId);
  }

  // Отправить вопрос
  askQuestion(chatId: string, question: string, requestId: string) {
    return this.chatsApi.askQuestion(requestId, chatId, { question });
  }

  // Получить состояние обработки вопроса
  getRun(runId: string) {
    return this.runsApi.getRun(runId);
  }

  // Ответить на уточняющий вопрос
  answerClarification(runId: string, answer: ClarificationAnswer) {
    return this.runsApi.answerClarification(runId, answer);
  }

  // Отменить обработку
  cancelRun(runId: string) {
    return this.runsApi.cancelRun(runId);
  }

  // Повторно выполнить запрос
  rerunQuery(runId: string, requestId: string) {
    return this.runsApi.rerunQuery(requestId, runId);
  }

  // Изменить параметры и выполнить запрос заново
  refineRun(
    runId: string,
    requestId: string,
    body: RefineRunRequest,
  ) {
    return this.runsApi.refineRun(requestId, runId, body);
  }

  // Получить строки результата
  getRunResult(runId: string, offset = 0, limit = 100) {
    return this.runsApi.getRunResult(runId, offset, limit);
  }

  // Получить файл Excel
  exportRunResult(runId: string) {
    return this.runsApi.exportRunResult(runId);
  }
}
export default ChatApiService
