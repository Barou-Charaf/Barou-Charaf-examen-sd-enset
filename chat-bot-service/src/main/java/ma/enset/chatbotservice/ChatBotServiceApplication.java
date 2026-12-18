package ma.enset.chatbotservice;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@org.springframework.context.annotation.Import(ma.enset.common.MvcSecurity.class)
@org.springframework.scheduling.annotation.EnableScheduling
@SpringBootApplication
public class ChatBotServiceApplication {
    public static void main(String[] args) {
        SpringApplication.run(ChatBotServiceApplication.class, args);
    }
}
