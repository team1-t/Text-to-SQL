import { DestroyRef, Injectable, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { ChatApiService, RunEventsService } from '@entities/chat';
import { Run, RunStatus } from '@shared/api/generated/backend';
import { EMPTY, Subscription, catchError, exhaustMap, merge, takeWhile, timer } from 'rxjs';
import { chatError } from './chat-error';

function isFinished(run: Run): boolean {
  return ['SUCCEEDED', 'REFUSED', 'FAILED', 'CANCELLED', 'EXPIRED'].includes(run.status);
}

@Injectable()
export class RunMonitor {
  private readonly api = inject(ChatApiService);
  private readonly events = inject(RunEventsService);
  private readonly destroyRef = inject(DestroyRef);
  private watchRequest?: Subscription;

  readonly run = signal<Run | null>(null);
  readonly runId = signal<string | null>(null);
  readonly statusError = signal(false);
  readonly error = signal('');
  readonly inProgress = computed(() => {
    const run = this.run();
    return this.runId() !== null && (!run || run.id !== this.runId() || !isFinished(run));
  });
  readonly statusLabels: Record<RunStatus, string> = {
    RECEIVED: 'Вопрос получен',
    ANALYZING: 'Анализируем вопрос',
    AWAITING_CLARIFICATION: 'Нужно уточнение',
    GENERATING: 'Формируем SQL',
    VALIDATING: 'Проверяем запрос',
    EXECUTING: 'Выполняем запрос',
    VERIFYING: 'Проверяем результат',
    SUCCEEDED: 'Обработка завершена',
    REFUSED: 'В выполнении отказано',
    FAILED: 'Возникла ошибка',
    CANCELLED: 'Обработка отменена',
    EXPIRED: 'Срок обработки истёк',
  };

  reset(): void {
    this.watchRequest?.unsubscribe();
    this.watchRequest = undefined;
    this.run.set(null);
    this.runId.set(null);
    this.statusError.set(false);
    this.error.set('');
  }

  watch(runId: string, onHistoryChanged: () => void): void {
    this.reset();
    this.runId.set(runId);
    let lastStatus: RunStatus | undefined;
    const events$ = this.events.listen(runId).pipe(catchError(error => {
      console.warn('Поток событий недоступен. Состояние проверяется через GET.', error);
      return EMPTY;
    }));
    this.watchRequest = merge(timer(0, 5000), events$).pipe(
      exhaustMap(() => this.api.getRun(runId)),
      takeWhile(run => !isFinished(run), true),
      takeUntilDestroyed(this.destroyRef),
    ).subscribe({
      next: run => {
        this.run.set(run);
        if (lastStatus !== run.status) {
          lastStatus = run.status;
          if (run.status === 'AWAITING_CLARIFICATION' || isFinished(run)) onHistoryChanged();
        }
      },
      error: error => {
        this.statusError.set(true);
        this.error.set(chatError('Не удалось получить состояние обработки', error));
      },
    });
  }
}
