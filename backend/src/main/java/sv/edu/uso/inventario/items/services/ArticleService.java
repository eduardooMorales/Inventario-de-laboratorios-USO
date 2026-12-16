package sv.edu.uso.inventario.items.services;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import sv.edu.uso.inventario.items.models.Article;
import sv.edu.uso.inventario.items.repositories.ArticleRepository;

import java.util.Optional;

@ApplicationScoped
public class ArticleService {
    @Inject
    ArticleRepository articles;

    public Optional<Article> findByCode(String code) {
        return articles.findByCode(code);
    }
}
