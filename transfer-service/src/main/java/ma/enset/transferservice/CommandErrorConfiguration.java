package ma.enset.transferservice;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Bean;
import org.axonframework.config.ConfigurerModule;
import org.axonframework.modelling.command.AggregateNotFoundException;
@Configuration
public class CommandErrorConfiguration {
    @Bean public ConfigurerModule commandErrors() {
        return configurer -> configurer.onInitialize(c -> c.commandBus().registerHandlerInterceptor((unit,chain) -> {
            try { return chain.proceed(); }
            catch (AggregateNotFoundException e) { throw new TransferException("TRANSFER_NOT_FOUND","Virement inconnu"); }
        }));
    }
}
