package sv.edu.uso.inventario.items.repositories;

import io.quarkus.hibernate.orm.panache.PanacheRepositoryBase;
import jakarta.enterprise.context.ApplicationScoped;
import sv.edu.uso.inventario.items.models.Article;

import java.util.Locale;
import java.util.Optional;

@ApplicationScoped
public class ArticleRepository implements PanacheRepositoryBase<Article, Integer> {
    public Optional<Article> findByCode(String code) {
        return find("lower(code) = ?1", code.toLowerCase(Locale.ROOT)).firstResultOptional();
    }
}
