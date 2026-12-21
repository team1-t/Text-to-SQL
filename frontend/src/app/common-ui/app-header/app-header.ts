// import { Component, computed, effect, inject } from '@angular/core';
// import { TuiButton } from '@taiga-ui/core';
// import { Router, RouterOutlet } from '@angular/router';
//
// @Component({
//   selector: 'app-header',
//   standalone: true,
//   templateUrl: './app-header.html',
//   styleUrl: './app-header.css',
//   imports: [TuiButton, RouterOutlet],
// })
// export class AppHeader {
//   readonly session = inject(KeycloakSession);
//   readonly initials = computed(() =>
//     this.session.name().split(/\s+/).slice(0, 2).map((part) => part.charAt(0)).join('').toUpperCase(),
//   );
//
//   constructor() {
//     const router = inject(Router);
//     effect(() => {
//       if (!this.session.signedIn()) {
//         void router.navigateByUrl('/', { replaceUrl: true });
//       }
//     });
//   }
// }
