import { Component } from '@angular/core';
import { RouterOutlet, Router } from '@angular/router';
import { ChatbotWidgetComponent } from './features/chatbot/chatbot-widget.component';

@Component({
  selector: 'app-root',
  standalone: true,
  imports: [RouterOutlet, ChatbotWidgetComponent],
  templateUrl: './app.component.html',
  styleUrl: './app.component.css'
})
export class AppComponent {
  title = 'frontend-web';

  constructor(private router: Router) {}

  /**
   * Determina si mostrar el chatbot.
   * No mostrar en rutas de admin (para pruebas, se puede cambiar esta lógica).
   */
  shouldShowChatbot(): boolean {
    const currentUrl = this.router.url;
    // Mostrar solo si NO estamos en rutas de admin
    return !currentUrl.startsWith('/admin');
  }
}
