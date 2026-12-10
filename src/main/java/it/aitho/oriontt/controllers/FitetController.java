package it.aitho.oriontt.controllers;

import it.aitho.oriontt.dto.fitet.FitetRankingResponseDTO;
import it.aitho.oriontt.services.FitetService;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/fitet")
public class FitetController {
    private final FitetService fitetService;

    public FitetController(FitetService fitetService) {
        this.fitetService = fitetService;
    }

    @GetMapping("/{cardNumber}")
    public FitetRankingResponseDTO getFitetRanking(@PathVariable String cardNumber) {
        return fitetService.getFitetRanking(cardNumber);
    }
}