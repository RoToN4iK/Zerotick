package me.roton.zerotick.meta;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.info.BuildProperties;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/meta")
public class MetaController {

    private final ObjectProvider<BuildProperties> provider;

    public MetaController(ObjectProvider<BuildProperties> objectProvider) {
        this.provider = objectProvider;
    }

    @GetMapping
    public MetaResponse get() {
        BuildProperties build = provider.getIfAvailable();

        if (build == null) {
            return new MetaResponse("Zerotick", "dev");
        }

        return new MetaResponse("Zerotick", build.getVersion());
    }
}
