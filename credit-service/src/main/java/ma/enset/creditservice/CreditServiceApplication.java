package ma.enset.creditservice;

import ma.enset.common.MvcSecurity;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Import;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@Import(MvcSecurity.class)
@EnableScheduling
public class CreditServiceApplication {
  public static void main(String[] args) {
    SpringApplication.run(CreditServiceApplication.class, args);
  }
}
