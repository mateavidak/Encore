package com.example.evently;

import com.journeyapps.barcodescanner.CaptureActivity;
import com.journeyapps.barcodescanner.DecoratedBarcodeView;

public class SecurityCaptureActivity extends CaptureActivity {
    @Override
    protected DecoratedBarcodeView initializeContent() {
        DecoratedBarcodeView barcodeView = super.initializeContent();
        barcodeView.getViewFinder().setLaserVisibility(false);
        return barcodeView;
    }
}
