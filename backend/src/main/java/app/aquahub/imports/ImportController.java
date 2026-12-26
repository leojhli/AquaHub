package app.aquahub.imports;

import app.aquahub.activity.Logged;
import app.aquahub.auth.ClubUser;
import app.aquahub.imports.ImportService.PastImport;
import app.aquahub.imports.ImportService.Result;
import java.io.IOException;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/imports")
class ImportController {
    private final ImportService imports;

    ImportController(ImportService imports) {
        this.imports = imports;
    }

    @GetMapping
    List<PastImport> list() {
        return imports.list();
    }

    @PostMapping("/check")
    Result check(@RequestParam MultipartFile file) throws IOException {
        return imports.check(file.getBytes());
    }

    @PostMapping
    @Logged("Imported results")
    Result save(@RequestParam MultipartFile file, @AuthenticationPrincipal ClubUser user) throws IOException {
        String name = file.getOriginalFilename() == null ? "results.csv" : file.getOriginalFilename();
        return imports.save(file.getBytes(), name, user.id());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Logged("Undid an import")
    void undo(@PathVariable long id) {
        imports.undo(id);
    }
}
