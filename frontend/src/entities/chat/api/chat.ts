import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import * as api from '@shared/api/generated/backend';
import { Observable } from 'rxjs';

@Injectable({ providedIn: 'root' })
export class ChatApiService {
  private readonly http = inject(HttpClient);

  // Orval возвращает Promise, но поддерживает AbortSignal. Сохраняем отмену через RxJS.
  private request<T>(call: (signal: AbortSignal) => Promise<T>): Observable<T> {
    return new Observable<T>(subscriber => {
      const controller = new AbortController();
      void call(controller.signal).then(
        value => { subscriber.next(value); subscriber.complete(); },
        error => subscriber.error(error),
      );
      return () => controller.abort();
    });
  }

  // Сгенерированные мутации не принимают Idempotency-Key. Добавляем его только
  // к конкретному запросу и передаём запрос обычному HttpClient с interceptor авторизации.
  private idempotentClient(key: string): HttpClient {
    return new HttpClient({
      handle: request => this.http.request(request.clone({ setHeaders: { 'Idempotency-Key': key } })),
    });
  }

  listChats(limit?: number, cursor?: string) {
    return this.request(signal => api.listChats(this.http, { limit, cursor }, { signal }));
  }

  createChat() {
    return this.request(signal => api.createChat(this.http, {}, { signal }));
  }

  getChat(chatId: string) {
    return this.request(signal => api.getChat(this.http, chatId, { signal }));
  }

  listMessages(chatId: string, limit?: number, cursor?: string) {
    return this.request(signal => api.listMessages(this.http, chatId, { limit, cursor }, { signal }));
  }

  renameChat(chatId: string, title: string) {
    return this.request(signal => api.renameChat(this.http, chatId, { title }, { signal }));
  }

  deleteChat(chatId: string) {
    return this.request(signal => api.deleteChat(this.http, chatId, { signal }));
  }

  askQuestion(chatId: string, question: string, requestId: string) {
    return this.request(signal => api.askQuestion(this.idempotentClient(requestId), chatId, { question }, { signal }));
  }

  getRun(runId: string) {
    return this.request(signal => api.getRun(this.http, runId, { signal }));
  }

  answerClarification(runId: string, answer: api.ClarificationAnswer) {
    return this.request(signal => api.answerClarification(this.http, runId, answer, { signal }));
  }

  cancelRun(runId: string) {
    return this.request(signal => api.cancelRun(this.http, runId, { signal }));
  }

  rerunQuery(runId: string, requestId: string) {
    return this.request(signal => api.rerunQuery(this.idempotentClient(requestId), runId, { signal }));
  }

  refineRun(runId: string, requestId: string, body: api.RefineRunRequest) {
    return this.request(signal => api.refineRun(this.idempotentClient(requestId), runId, body, { signal }));
  }

  getRunResult(runId: string, offset = 0, limit = 100) {
    return this.request(signal => api.getRunResult(this.http, runId, { offset, limit }, { signal }));
  }

  exportRunResult(runId: string) {
    return this.request(signal => api.exportRunResult(this.http, runId, { signal }));
  }
}
