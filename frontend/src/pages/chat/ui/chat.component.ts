import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, computed, DestroyRef, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { TuiAxes, TuiBarChart, TuiLineChart } from '@taiga-ui/addon-charts';
import { TuiButton, TuiIcon } from '@taiga-ui/core';
import { EMPTY, Observable, Subscription, catchError, expand, finalize, merge, reduce, switchMap, tap, timer, exhaustMap } from 'rxjs';
import { Chat as ChatDto, ClarificationAnswer, Interpretation, Message, MessagePage, ResultPage, Run, RunStatus } from '@app/api/generated';
import ChatApiService from '@entities/chat/api/chat';
import { RunEventsService } from '@entities/chat/api/run-events';

interface ChartView {
  type: 'bar' | 'line' | 'card';
  labels: string[];
  yLabels: string[];
  bars: number[][];
  points: Array<[number, number]>;
  x: number;
  width: number;
  y: number;
  height: number;
  card: string;
  validRows: number;
  skippedRows: number;
}

@Component({
  selector: 'app-chat',
  imports: [TuiAxes, TuiBarChart, TuiButton, TuiIcon, TuiLineChart, FormsModule],
  templateUrl: './chat.component.html',
  styleUrl: './chat.component.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class Chat {
  private readonly chatService = inject(ChatApiService);
  private readonly runEvents = inject(RunEventsService);
  private readonly destroyRef = inject(DestroyRef);
  private runWatch?: Subscription;
  private viewVersion = 0;
  private messagesRequest = 0;
  private chatListVersion = 0;
  private readonly questionKeys = new Map<string, string>();
  private readonly rerunKeys = new Map<string, string>();
  private readonly refineKeys = new Map<string, string>();

  question = '';
  clarificationText = '';
  resultSearch = '';
  renameTitle = '';
  interpretationDraft: Interpretation | null = null;
  filterValues: string[] = [];
  chartType: 'bar' | 'line' | 'card' = 'bar';
  chartXIndex = 0;
  chartYIndex = 0;

  readonly chats = signal<ChatDto[]>([]);
  readonly nextChatCursor = signal<string | null>(null);
  readonly messages = signal<Message[]>([]);
  readonly activeChatId = signal<string | null>(null);
  readonly run = signal<Run | null>(null);
  readonly watchedRunId = signal<string | null>(null);
  readonly statusError = signal(false);
  readonly refineRunId = signal<string | null>(null);
  readonly result = signal<ResultPage | null>(null);
  readonly chart = signal<ChartView | null>(null);
  readonly resultRunId = signal<string | null>(null);
  readonly hiddenColumns = signal<number[]>([]);
  readonly sortColumn = signal<number | null>(null);
  readonly sortAscending = signal(true);
  readonly resultPage = signal(0);
  readonly error = signal('');
  readonly busy = signal(false);
  readonly loadingChats = signal(false);
  readonly loadingChat = signal(false);
  readonly loadingMessages = signal(false);
  readonly loadingResult = signal(false);
  readonly operation = signal(false);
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
  readonly activeChat = computed(() => this.chats().find(chat => chat.id === this.activeChatId()));
  readonly runInProgress = computed(() => {
    const run = this.run();
    const runId = this.watchedRunId();
    return runId !== null && (run === null || run.id !== runId || !this.isFinished(run));
  });

  constructor() {
    this.loadChats();
    this.destroyRef.onDestroy(() => this.runWatch?.unsubscribe());
  }

  loadChats(cursor?: string): void {
    if (this.loadingChats()) return;
    const request = ++this.chatListVersion;
    this.loadingChats.set(true);
    this.chatService.listChats(100, cursor).pipe(
      takeUntilDestroyed(this.destroyRef),
      finalize(() => this.loadingChats.set(false)),
    ).subscribe({
      next: page => {
        if (request !== this.chatListVersion) return;
        this.chats.set(cursor ? [...this.chats(), ...page.items] : page.items);
        this.nextChatCursor.set(page.nextCursor);
      },
      error: error => this.showError('Не удалось загрузить список диалогов', error),
    });
  }

  newDialog(): void {
    if (this.busy() || this.operation()) return;
    this.resetView();
  }

  openChat(chatId: string): void {
    if (this.busy() || this.operation()) return;
    this.resetView();
    this.activeChatId.set(chatId);
    const version = this.viewVersion;
    this.loadingChat.set(true);
    this.reloadMessages(chatId, version);
    this.chatService.getChat(chatId).pipe(
      takeUntilDestroyed(this.destroyRef),
      finalize(() => { if (version === this.viewVersion) this.loadingChat.set(false); }),
    ).subscribe({
      next: chat => {
        if (version === this.viewVersion && chat.activeRunId) this.watchRun(chat.activeRunId, chatId, version);
      },
      error: error => {
        if (version === this.viewVersion) this.showError('Не удалось открыть диалог', error);
      },
    });
  }

  sendQuestion(): void {
    const text = this.question.trim();
    if (!text || text.length > 2000 || this.loadingChat() || this.busy() || this.operation() || this.runInProgress()) return;
    const version = this.viewVersion;
    this.error.set('');
    this.busy.set(true);

    const chat$: Observable<ChatDto> = this.activeChatId()
      ? this.chatService.getChat(this.activeChatId()!)
      : this.chatService.createChat().pipe(tap(chat => {
        this.activeChatId.set(chat.id);
        this.chats.update(chats => [chat, ...chats.filter(item => item.id !== chat.id)]);
      }));

    chat$.pipe(
      switchMap(chat => {
        const operationId = `${chat.id}\n${text}`;
        const key = this.questionKeys.get(operationId) ?? crypto.randomUUID();
        this.questionKeys.set(operationId, key);
        return this.chatService.askQuestion(chat.id, text, key).pipe(
          tap(accepted => {
            this.questionKeys.delete(operationId);
            if (version !== this.viewVersion) return;
            this.question = '';
            this.reloadMessages(chat.id, version);
            this.watchRun(accepted.runId, chat.id, version);
          }),
        );
      }),
      takeUntilDestroyed(this.destroyRef),
      finalize(() => this.busy.set(false)),
    ).subscribe({ error: error => this.showError('Не удалось отправить вопрос', error) });
  }

  answerClarification(answer: ClarificationAnswer): void {
    const run = this.run();
    const chatId = this.activeChatId();
    if (!run || !chatId || run.status !== 'AWAITING_CLARIFICATION' || this.operation()) return;
    if (!answer.optionId && (!answer.text?.trim() || answer.text.length > 500)) return;
    this.operation.set(true);
    this.chatService.answerClarification(run.id, answer).pipe(
      takeUntilDestroyed(this.destroyRef),
      finalize(() => this.operation.set(false)),
    ).subscribe({
      next: accepted => {
        this.clarificationText = '';
        this.error.set('');
        this.reloadMessages(chatId, this.viewVersion);
        this.watchRun(accepted.runId, chatId, this.viewVersion);
      },
      error: error => this.showError('Не удалось отправить уточнение', error),
    });
  }

  cancelRun(): void {
    const run = this.run();
    if (!run || this.operation() || !this.runInProgress()) return;
    this.operation.set(true);
    this.chatService.cancelRun(run.id).pipe(
      takeUntilDestroyed(this.destroyRef),
      finalize(() => this.operation.set(false)),
    ).subscribe({
      next: () => this.error.set('Запрос на отмену отправлен. Ожидаем подтверждения.'),
      error: error => this.showError('Не удалось отменить обработку', error),
    });
  }

  retryRunStatus(): void {
    const runId = this.watchedRunId();
    const chatId = this.activeChatId();
    if (runId && chatId) this.watchRun(runId, chatId, this.viewVersion);
  }

  rerun(runId: string): void {
    const chatId = this.activeChatId();
    if (!chatId || this.operation() || this.runInProgress()) return;
    const key = this.rerunKeys.get(runId) ?? crypto.randomUUID();
    this.rerunKeys.set(runId, key);
    this.operation.set(true);
    this.chatService.rerunQuery(runId, key).pipe(
      takeUntilDestroyed(this.destroyRef),
      finalize(() => this.operation.set(false)),
    ).subscribe({
      next: accepted => {
        this.rerunKeys.delete(runId);
        this.error.set('');
        this.watchRun(accepted.runId, chatId, this.viewVersion);
      },
      error: error => this.showError('Не удалось повторить запрос', error),
    });
  }

  editInterpretation(runId: string, interpretation: Interpretation): void {
    this.interpretationDraft = structuredClone(interpretation);
    this.filterValues = interpretation.filters.map(filter => JSON.stringify(filter.value));
    this.refineRunId.set(runId);
    this.error.set('');
  }

  closeInterpretation(): void {
    this.interpretationDraft = null;
    this.filterValues = [];
    this.refineRunId.set(null);
  }

  addFilter(): void {
    this.interpretationDraft?.filters.push({ column: '', op: '=', value: null });
    this.filterValues.push('null');
  }

  removeFilter(index: number): void {
    this.interpretationDraft?.filters.splice(index, 1);
    this.filterValues.splice(index, 1);
  }

  refineRun(): void {
    const runId = this.refineRunId();
    const chatId = this.activeChatId();
    if (!runId || !chatId || !this.interpretationDraft || this.operation() || this.runInProgress()) return;
    const interpretation = structuredClone(this.interpretationDraft);
    if (interpretation.metrics.some(metric => !metric.name.trim()) ||
      interpretation.dimensions.some(dimension => !dimension.name.trim()) ||
      interpretation.filters.some(filter => !filter.column.trim())) {
      this.error.set('Заполните названия показателей, разрезов и поля фильтров.');
      return;
    }
    try {
      interpretation.filters.forEach((filter, index) => { filter.value = JSON.parse(this.filterValues[index]); });
    } catch {
      this.error.set('Проверьте значения фильтров. Текст нужно заключить в двойные кавычки.');
      return;
    }
    const operationId = `${runId}\n${JSON.stringify(interpretation)}`;
    const key = this.refineKeys.get(operationId) ?? crypto.randomUUID();
    this.refineKeys.set(operationId, key);
    this.operation.set(true);
    this.chatService.refineRun(runId, key, { interpretation }).pipe(
      takeUntilDestroyed(this.destroyRef),
      finalize(() => this.operation.set(false)),
    ).subscribe({
      next: accepted => {
        this.refineKeys.delete(operationId);
        this.closeInterpretation();
        this.error.set('');
        this.watchRun(accepted.runId, chatId, this.viewVersion);
      },
      error: error => this.showError('Не удалось изменить параметры и повторить запрос', error),
    });
  }

  renameChat(): void {
    const chatId = this.activeChatId();
    const title = this.renameTitle.trim();
    if (!chatId || !title || title.length > 120 || this.operation()) return;
    this.operation.set(true);
    this.chatService.renameChat(chatId, title).pipe(
      takeUntilDestroyed(this.destroyRef),
      finalize(() => this.operation.set(false)),
    ).subscribe({
      next: chat => {
        this.chats.update(chats => chats.map(item => item.id === chat.id ? chat : item));
        this.renameTitle = '';
        this.error.set('');
      },
      error: error => this.showError('Не удалось переименовать диалог', error),
    });
  }

  deleteChat(): void {
    const chatId = this.activeChatId();
    if (!chatId || this.operation() || !window.confirm('Удалить этот диалог?')) return;
    this.operation.set(true);
    this.chatService.deleteChat(chatId).pipe(
      takeUntilDestroyed(this.destroyRef),
      finalize(() => this.operation.set(false)),
    ).subscribe({
      next: () => {
        this.chats.update(chats => chats.filter(chat => chat.id !== chatId));
        this.resetView();
      },
      error: error => this.showError('Не удалось удалить диалог', error),
    });
  }

  loadResult(runId: string): void {
    if (this.loadingResult()) return;
    const version = this.viewVersion;
    this.loadingResult.set(true);
    this.chatService.getRunResult(runId, 0, 500).pipe(
      expand(page => {
        const nextOffset = page.offset + page.limit;
        return page.rows.length === page.limit && nextOffset < page.totalRows && nextOffset <= 999
          ? this.chatService.getRunResult(runId, nextOffset, 500)
          : EMPTY;
      }),
      reduce((combined: ResultPage | null, page: ResultPage) => combined
        ? { ...combined, rows: [...combined.rows, ...page.rows], truncated: combined.truncated || page.truncated }
        : page, null),
      takeUntilDestroyed(this.destroyRef),
      finalize(() => this.loadingResult.set(false)),
    ).subscribe({
      next: page => {
        if (version !== this.viewVersion || !page) return;
        this.resultRunId.set(runId);
        this.result.set(page);
        this.chart.set(null);
        this.chartXIndex = 0;
        this.chartYIndex = Math.min(1, page.columns.length - 1);
        this.hiddenColumns.set([]);
        this.sortColumn.set(null);
        this.resultPage.set(0);
        this.resultSearch = '';
        this.error.set('');
      },
      error: error => {
        if (version === this.viewVersion) this.showError('Не удалось получить таблицу. Если результат устарел, повторите запрос.', error);
      },
    });
  }

  exportResult(runId: string): void {
    this.chatService.exportRunResult(runId).pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: file => {
        const url = URL.createObjectURL(file);
        const link = document.createElement('a');
        link.href = url;
        link.download = 'result.xlsx';
        link.click();
        setTimeout(() => URL.revokeObjectURL(url), 1000);
      },
      error: error => this.showError('Не удалось скачать Excel', error),
    });
  }

  toggleColumn(index: number): void {
    this.hiddenColumns.update(hidden => hidden.includes(index) ? hidden.filter(item => item !== index) : [...hidden, index]);
  }

  sortBy(index: number): void {
    this.chart.set(null);
    if (this.sortColumn() === index) {
      this.sortAscending.update(value => !value);
    } else {
      this.sortColumn.set(index);
      this.sortAscending.set(true);
    }
    this.resultPage.set(0);
  }

  filteredRows(): ResultPage['rows'] {
    const rows = this.result()?.rows ?? [];
    const query = this.resultSearch.trim().toLocaleLowerCase();
    const filtered = query ? rows.filter(row => row.some(value => String(value ?? '').toLocaleLowerCase().includes(query))) : rows;
    const column = this.sortColumn();
    if (column === null) return filtered;
    const direction = this.sortAscending() ? 1 : -1;
    return [...filtered].sort((a, b) => {
      const left = a[column];
      const right = b[column];
      if (typeof left === 'number' && typeof right === 'number') return (left - right) * direction;
      const columnType = this.result()?.columns[column]?.type.toLowerCase() ?? '';
      if (columnType.startsWith('decimal') && typeof left === 'string' && typeof right === 'string') {
        return this.compareDecimals(left, right) * direction;
      }
      return String(left ?? '').localeCompare(String(right ?? ''), undefined, { numeric: true }) * direction;
    });
  }

  visibleRows(): ResultPage['rows'] {
    const offset = this.resultPage() * 100;
    return this.filteredRows().slice(offset, offset + 100);
  }

  buildChart(): void {
    const result = this.result();
    const rows = this.filteredRows();
    if (!result || !result.columns.length) return;
    if (this.chartType === 'card') {
      if (rows.length !== 1 || result.columns.length !== 1 || rows[0][0] === null) {
        this.error.set('Для карточки нужен результат из одной строки и одного столбца.');
        return;
      }
      this.chart.set({ type: 'card', labels: [], yLabels: [], bars: [], points: [], x: 0, width: 1, y: 0, height: 1,
        card: String(rows[0][0]), validRows: 1, skippedRows: 0 });
      this.error.set('');
      return;
    }
    const values: Array<{ label: string; x: number; y: number }> = [];
    let skippedRows = 0;
    for (const row of rows) {
      const label = row[this.chartXIndex];
      const number = row[this.chartYIndex];
      const y = number === null || number === undefined || number === '' ? NaN : Number(number);
      const x = this.chartType === 'line' && typeof label === 'string' ? Date.parse(label) / 86400000 : values.length;
      if (label === null || label === undefined || !Number.isFinite(y) || !Number.isFinite(x)) {
        skippedRows++;
        continue;
      }
      values.push({ label: String(label), x, y });
    }
    if (!values.length) {
      this.error.set('Не нашлось подходящих строк. Для графика выберите числовой столбец, для линейного графика ещё и столбец с датой.');
      return;
    }
    if (this.chartType === 'line') values.sort((a, b) => a.x - b.x);
    const shown = values.slice(0, 30);
    const xMin = shown[0].x;
    const xMax = shown[shown.length - 1].x;
    const yMin = Math.min(0, ...shown.map(item => item.y));
    const yMax = Math.max(0, ...shown.map(item => item.y));
    this.chart.set({
      type: this.chartType,
      labels: shown.map(item => item.label),
      yLabels: [yMin.toLocaleString('ru-RU'), yMax.toLocaleString('ru-RU')],
      bars: [shown.map(item => item.y)],
      points: shown.map(item => [item.x, item.y]),
      x: xMin,
      width: Math.max(1, xMax - xMin),
      y: yMin,
      height: Math.max(1, yMax - yMin),
      card: '',
      validRows: values.length,
      skippedRows,
    });
    this.error.set('');
  }

  private compareDecimals(a: string, b: string): number {
    const parse = (value: string) => {
      const match = /^([+-]?)(\d+)(?:\.(\d+))?$/.exec(value);
      if (!match) return null;
      const integer = match[2].replace(/^0+(?=\d)/, '');
      const fraction = (match[3] ?? '').replace(/0+$/, '');
      const sign = match[1] === '-' && (integer !== '0' || fraction !== '') ? -1 : 1;
      return { integer, fraction, sign };
    };
    const left = parse(a);
    const right = parse(b);
    if (!left || !right) return a.localeCompare(b);
    if (left.sign !== right.sign) return left.sign - right.sign;
    if (left.integer.length !== right.integer.length) return (left.integer.length - right.integer.length) * left.sign;
    const whole = left.integer.localeCompare(right.integer);
    if (whole !== 0) return whole * left.sign;
    const length = Math.max(left.fraction.length, right.fraction.length);
    return left.fraction.padEnd(length, '0').localeCompare(right.fraction.padEnd(length, '0')) * left.sign;
  }

  private resetView(): void {
    this.viewVersion++;
    this.messagesRequest++;
    this.runWatch?.unsubscribe();
    this.activeChatId.set(null);
    this.messages.set([]);
    this.run.set(null);
    this.watchedRunId.set(null);
    this.statusError.set(false);
    this.loadingChat.set(false);
    this.result.set(null);
    this.chart.set(null);
    this.resultRunId.set(null);
    this.error.set('');
    this.loadingMessages.set(false);
    this.question = '';
    this.clarificationText = '';
    this.closeInterpretation();
  }

  private reloadMessages(chatId: string, version: number): void {
    const request = ++this.messagesRequest;
    this.loadingMessages.set(true);
    this.chatService.listMessages(chatId, 100).pipe(
      expand((page: MessagePage) => page.nextCursor ? this.chatService.listMessages(chatId, 100, page.nextCursor) : EMPTY),
      reduce((items: Message[], page: MessagePage) => [...items, ...page.items], []),
      takeUntilDestroyed(this.destroyRef),
      finalize(() => {
        if (version === this.viewVersion && request === this.messagesRequest) this.loadingMessages.set(false);
      }),
    ).subscribe({
      next: messages => {
        if (version === this.viewVersion && request === this.messagesRequest) this.messages.set(messages);
      },
      error: error => {
        if (version === this.viewVersion && request === this.messagesRequest) this.showError('Не удалось загрузить историю', error);
      },
    });
  }

  private watchRun(runId: string, chatId: string, version: number): void {
    this.runWatch?.unsubscribe();
    this.watchedRunId.set(runId);
    this.run.set(null);
    this.statusError.set(false);
    let lastStatus = '';
    const events$ = this.runEvents.listen(runId).pipe(catchError(error => {
      console.warn('Поток событий недоступен. Состояние проверяется через GET.', error);
      return EMPTY;
    }));
    this.runWatch = merge(timer(0, 5000), events$).pipe(
      exhaustMap(() => this.chatService.getRun(runId)),
      takeUntilDestroyed(this.destroyRef),
    ).subscribe({
      next: run => {
        if (version !== this.viewVersion) return;
        this.run.set(run);
        if (lastStatus !== run.status) {
          lastStatus = run.status;
          if (run.status === 'AWAITING_CLARIFICATION' || this.isFinished(run)) this.reloadMessages(chatId, version);
        }
        if (this.isFinished(run)) this.runWatch?.unsubscribe();
      },
      error: error => {
        if (version === this.viewVersion) {
          this.statusError.set(true);
          this.showError('Не удалось получить состояние обработки', error);
        }
      },
    });
  }

  private isFinished(run: Run): boolean {
    return ['SUCCEEDED', 'REFUSED', 'FAILED', 'CANCELLED', 'EXPIRED'].includes(run.status);
  }

  private showError(message: string, error: unknown): void {
    console.error(message, error);
    if (error instanceof HttpErrorResponse) {
      if (error.status === 401) return this.error.set(`${message}. Необходима авторизация.`);
      if (error.status === 501) return this.error.set(`${message}. Этот метод ещё не реализован на бэкенде (501).`);
      if (error.status === 0) return this.error.set(`${message}. Проверьте запуск бэкенда и прокси.`);
    }
    this.error.set(message);
  }
}
