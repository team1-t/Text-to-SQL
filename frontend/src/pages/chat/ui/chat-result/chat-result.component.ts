import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { TuiAxes, TuiBarChart, TuiLineChart } from '@taiga-ui/addon-charts';
import { ChatResultModel } from '../../model/chat-result';

@Component({
  selector: 'app-chat-result',
  imports: [FormsModule, TuiAxes, TuiBarChart, TuiLineChart],
  templateUrl: './chat-result.component.html',
  styleUrl: './chat-result.component.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ChatResultComponent {
  readonly model = inject(ChatResultModel);
}
