
@PostMapping("/crop/{pdfId}")
public ResponseEntity<?> cropPdf(

        @PathVariable Long pdfId,

        @RequestParam Integer pageNumber,

        @RequestParam(required = false, defaultValue = "0")
        Float x,

        @RequestParam(required = false, defaultValue = "0")
        Float y,

        @RequestParam Float width,

        @RequestParam Float height,

        @RequestParam(
                value = "outputFileName",
                required = false
        )
        String outputFileName,

        HttpServletRequest request

) {

    try {

        String guestId = (String) request.getAttribute(
                GuestIdentityFilter.GUEST_ID_ATTRIBUTE
        );

        if (guestId == null || guestId.isBlank()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of(
                            "message",
                            "Guest identity is missing"
                    ));
        }

        String savedFileName = pdfCropService.cropPdf(
                pdfId,
                guestId,
                pageNumber,
                x,
                y,
                width,
                height,
                outputFileName
        );

        return ResponseEntity.ok(
                Map.of(
                        "message",
                        "PDF cropped successfully",
                        "fileName",
                        savedFileName
                )
        );

    } catch (Exception e) {

        e.printStackTrace();

        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(
                        Map.of(
                                "message",
                                "Error cropping PDF",
                                "error",
                                e.getMessage() != null
                                        ? e.getMessage()
                                        : "Unknown error"
                        )
                );
    }
}
