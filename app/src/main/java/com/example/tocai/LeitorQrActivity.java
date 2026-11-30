package com.example.tocai;

import android.view.View;
import android.view.ViewGroup;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.journeyapps.barcodescanner.CaptureActivity;
import com.journeyapps.barcodescanner.DecoratedBarcodeView;

/**
 * Leitor de QR Code do Tocaí: a câmera da biblioteca + um botão "‹" no canto superior
 * esquerdo para o cliente desistir de ler e voltar para a tela inicial do app.
 */
public class LeitorQrActivity extends CaptureActivity {

    @Override
    protected DecoratedBarcodeView initializeContent() {
        setContentView(R.layout.tela_leitor_qr);

        View voltar = findViewById(R.id.btnVoltarLeitor);
        voltar.setOnClickListener(v -> {
            // Fecha o leitor sem resultado; a MainActivity (tela inicial) fica visível.
            setResult(RESULT_CANCELED);
            finish();
        });

        // Mantém o botão abaixo da barra de status / recorte da tela.
        final ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) voltar.getLayoutParams();
        final int margemTopo = lp.topMargin;
        final int margemEsquerda = lp.leftMargin;
        ViewCompat.setOnApplyWindowInsetsListener(voltar, (view, insets) -> {
            Insets barras = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            lp.topMargin = margemTopo + barras.top;
            lp.leftMargin = margemEsquerda + barras.left;
            view.setLayoutParams(lp);
            return insets;
        });

        return findViewById(R.id.zxing_barcode_scanner);
    }
}
