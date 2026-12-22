import { ChangeDetectionStrategy, Component, EventEmitter, Input, OnChanges, Output, SimpleChanges, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Interpretation } from '@shared/api/generated/backend';

@Component({
  selector: 'app-interpretation-editor',
  imports: [FormsModule],
  templateUrl: './interpretation-editor.component.html',
  styleUrl: './interpretation-editor.component.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class InterpretationEditorComponent implements OnChanges {
  @Input({ required: true }) interpretation!: Interpretation;
  @Input() disabled = false;
  @Output() apply = new EventEmitter<Interpretation>();
  @Output() closed = new EventEmitter<void>();

  interpretationDraft: Interpretation | null = null;
  filterValues: string[] = [];
  readonly error = signal('');

  ngOnChanges(changes: SimpleChanges): void {
    if (changes['interpretation']) {
      this.interpretationDraft = structuredClone(this.interpretation);
      this.filterValues = this.interpretation.filters.map(filter => JSON.stringify(filter.value));
      this.error.set('');
    }
  }

  addFilter(): void {
    this.interpretationDraft?.filters.push({ column: '', op: '=', value: null });
    this.filterValues.push('null');
  }

  removeFilter(index: number): void {
    this.interpretationDraft?.filters.splice(index, 1);
    this.filterValues.splice(index, 1);
  }

  submit(): void {
    if (this.disabled || !this.interpretationDraft) return;
    const interpretation = structuredClone(this.interpretationDraft);
    if (interpretation.metrics.some(metric => !metric.name.trim()) ||
      interpretation.dimensions.some(dimension => !dimension.name.trim()) ||
      interpretation.filters.some(filter => !filter.column.trim())) {
      this.error.set('Заполните названия показателей, разрезов и поля фильтров.');
      return;
    }
    try {
      interpretation.filters.forEach((filter, index) => {
        filter.value = JSON.parse(this.filterValues[index]);
      });
    } catch {
      this.error.set('Проверьте значения фильтров. Текст нужно заключить в двойные кавычки.');
      return;
    }
    this.error.set('');
    this.apply.emit(interpretation);
  }
}
