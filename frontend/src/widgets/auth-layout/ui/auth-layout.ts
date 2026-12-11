import { ChangeDetectionStrategy, Component, input } from '@angular/core';
import { ProductBrand } from '@shared/ui/product-brand';

@Component({
  selector: 'app-auth-layout',
  imports: [ProductBrand],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './auth-layout.html',
  host: {
    class: 'auth-layout',
    '[class.verification]': 'variant() === "verification"',
  },
})
export class AuthLayout {
  readonly title = input.required<string>();
  readonly mobileTitle = input<string>();
  readonly description = input.required<string>();
  readonly mobileDescription = input<string>();
  readonly variant = input<'credentials' | 'verification'>('credentials');
}
