import { ChangeDetectionStrategy, Component } from '@angular/core';
import { TuiIcon } from '@taiga-ui/core';

@Component({
  selector: 'app-product-brand',
  imports: [TuiIcon],
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: { class: 'app-brand' },
  template: `
    <span class="app-brand-mark" aria-hidden="true">
      <tui-icon icon="@tui.square-terminal" />
    </span>
    <span>Text2SQL</span>
  `,
})
export class ProductBrand {}
