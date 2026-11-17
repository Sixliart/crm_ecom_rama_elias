import { Component, signal, computed, OnInit } from '@angular/core';
import { RouterOutlet, Router } from '@angular/router';
import { CommonModule } from '@angular/common';
import { ChatbotWidgetComponent } from './features/chatbot/chatbot-widget.component';

@Component({
  selector: 'app-root',
  standalone: true,
  imports: [RouterOutlet, CommonModule, ChatbotWidgetComponent],
  templateUrl: './app.component.html',
  styleUrl: './app.component.css'
})
export class AppComponent implements OnInit {
  title = 'frontend-web';
  currentUrl = signal('');

  shouldShowChatbot = computed(() => {
    return !this.currentUrl().startsWith('/admin');
  });

  constructor(private router: Router) {}

  ngOnInit(): void {
    this.currentUrl.set(this.router.url);
    this.router.events.subscribe(() => {
      this.currentUrl.set(this.router.url);
    });
  }
}
