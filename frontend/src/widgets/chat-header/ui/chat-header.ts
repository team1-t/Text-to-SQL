import { ChangeDetectionStrategy, Component } from '@angular/core';
import { SignOutButton } from '@features/sign-out';
import { ProductBrand } from '@shared/ui/product-brand';

@Component({
  selector: 'app-chat-header',
  imports: [ProductBrand, SignOutButton],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <header>
      <app-product-brand />
      <app-sign-out-button />
    </header>
  `,
  styleUrl: './chat-header.css',
})
export class ChatHeader {}
