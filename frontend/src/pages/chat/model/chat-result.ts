import { HttpErrorResponse } from '@angular/common/http';
import { DestroyRef, Injectable, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { ChatApiService } from '@entities/chat';
import { ResultPage } from '@shared/api/generated/backend';
import { EMPTY, Subscription, expand, finalize, reduce } from 'rxjs';
import { chatError } from './chat-error';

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

@Injectable()
export class ChatResultModel {
  private readonly api = inject(ChatApiService);
  private readonly destroyRef = inject(DestroyRef);
  private resultRequest?: Subscription;
  private exportRequest?: Subscription;

  readonly result = signal<ResultPage | null>(null);
  readonly chart = signal<ChartView | null>(null);
  readonly resultRunId = signal<string | null>(null);
  readonly loadingResult = signal(false);
  readonly error = signal('');
  readonly resultSearch = signal('');
  readonly hiddenColumns = signal<number[]>([]);
  readonly sortColumn = signal<number | null>(null);
  readonly sortAscending = signal(true);
  readonly resultPage = signal(0);
  chartType: 'bar' | 'line' | 'card' = 'bar';
  chartXIndex = 0;
  chartYIndex = 0;

  reset(): void {
    this.resultRequest?.unsubscribe();
    this.exportRequest?.unsubscribe();
    this.resultRequest = undefined;
    this.exportRequest = undefined;
    this.loadingResult.set(false);
    this.clearResult();
    this.error.set('');
  }

  private clearResult(): void {
    this.result.set(null);
    this.chart.set(null);
    this.resultRunId.set(null);
    this.hiddenColumns.set([]);
    this.sortColumn.set(null);
    this.sortAscending.set(true);
    this.resultPage.set(0);
    this.resultSearch.set('');
    this.chartXIndex = 0;
    this.chartYIndex = 0;
  }

  loadResult(runId: string): void {
    // Скрываем предыдущий результат до повторной проверки прав сервером.
    this.reset();
    this.loadingResult.set(true);
    this.resultRequest = this.api.getRunResult(runId, 0, 500).pipe(
      expand(page => {
        const nextOffset = page.offset + page.limit;
        return page.limit > 0 && page.rows.length === page.limit && nextOffset < page.totalRows && nextOffset <= 999
          ? this.api.getRunResult(runId, nextOffset, 500)
          : EMPTY;
      }),
      reduce((combined: ResultPage | null, page: ResultPage) => combined
        ? { ...combined, rows: [...combined.rows, ...page.rows], truncated: combined.truncated || page.truncated }
        : page, null),
      takeUntilDestroyed(this.destroyRef),
      finalize(() => this.loadingResult.set(false)),
    ).subscribe({
      next: page => {
        if (!page) return;
        this.resultRunId.set(runId);
        this.result.set(page);
        this.chartYIndex = Math.max(0, Math.min(1, page.columns.length - 1));
      },
      error: error => {
        this.clearResult();
        this.error.set(chatError('Не удалось получить таблицу', error));
      },
    });
  }

  exportResult(runId: string): void {
    this.exportRequest?.unsubscribe();
    this.error.set('');
    this.exportRequest = this.api.exportRunResult(runId).pipe(
      takeUntilDestroyed(this.destroyRef),
    ).subscribe({
      next: file => {
        const url = URL.createObjectURL(file);
        const link = document.createElement('a');
        link.href = url;
        link.download = 'result.xlsx';
        link.click();
        setTimeout(() => URL.revokeObjectURL(url), 1000);
      },
      error: error => {
        if (error instanceof HttpErrorResponse && [401, 403, 404, 409].includes(error.status)) {
          // Сервер отозвал доступ или срок результата истёк.
          this.resultRequest?.unsubscribe();
          this.clearResult();
        }
        this.error.set(chatError('Не удалось скачать Excel', error));
      },
    });
  }

  setSearch(value: string): void {
    this.resultSearch.set(value);
    this.resultPage.set(0);
    this.chart.set(null);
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

  readonly filteredRows = computed<ResultPage['rows']>(() => {
    const rows = this.result()?.rows ?? [];
    const query = this.resultSearch().trim().toLocaleLowerCase();
    const filtered = query ? rows.filter(row => row.some(value => String(value ?? '').toLocaleLowerCase().includes(query))) : rows;
    const column = this.sortColumn();
    if (column === null) return filtered;
    const direction = this.sortAscending() ? 1 : -1;
    const columnType = this.result()?.columns[column]?.type.toLowerCase() ?? '';
    return [...filtered].sort((a, b) => {
      const left = a[column];
      const right = b[column];
      if (typeof left === 'number' && typeof right === 'number') return (left - right) * direction;
      if (columnType.startsWith('decimal') && typeof left === 'string' && typeof right === 'string') {
        return this.compareDecimals(left, right) * direction;
      }
      return String(left ?? '').localeCompare(String(right ?? ''), undefined, { numeric: true }) * direction;
    });
  });

  readonly visibleRows = computed(() => {
    const offset = this.resultPage() * 100;
    return this.filteredRows().slice(offset, offset + 100);
  });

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

}
