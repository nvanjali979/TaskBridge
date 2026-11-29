package nl.taskbridge.shared.geo;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/addresses")
@Tag(name = "Addresses")
class AddressController {

    private final AddressLookupService lookup;

    AddressController(AddressLookupService lookup) {
        this.lookup = lookup;
    }

    @GetMapping("/lookup")
    @Operation(summary = "Look up a Dutch address by postcode and house number")
    GeocodedAddress lookup(
            @RequestParam @NotBlank String postcode,
            @RequestParam @Min(1) @Max(99999) int houseNumber,
            @RequestParam(required = false) @Size(max = 10) String addition) {
        return lookup.verify(postcode, houseNumber, addition);
    }
}
