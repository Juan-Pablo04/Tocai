package com.example.tocai;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.FileProvider;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;

import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

public class DonoQrActivity extends AppCompatActivity {

    private Bitmap qr;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.tela_dono_qr);
        Janela.ajustar(this);

        Repositorio repo = new Repositorio(this);
        JSONObject conta = repo.contaLogada();
        if (conta == null) {
            repo.sair(this);
            return;
        }

        String link = "tocai://bar/" + repo.idEstabelecimento(conta);

        ((TextView) findViewById(R.id.tvNomeEstabelecimento))
                .setText(Repositorio.texto(conta, "estabelecimento"));

        ((TextView) findViewById(R.id.tvLinkQr)).setText(link);

        qr = gerarQr(link, 800);
        if (qr == null) {
            Toast.makeText(this, "Não foi possível gerar o QR Code", Toast.LENGTH_SHORT).show();
        } else {
            ((ImageView) findViewById(R.id.imgQr)).setImageBitmap(qr);
        }

        findViewById(R.id.btnVoltar).setOnClickListener(v -> finish());
        findViewById(R.id.btnCompartilharQr).setOnClickListener(v -> compartilhar());
    }

    private Bitmap gerarQr(String texto, int tamanho) {
        try {
            Map<EncodeHintType, Object> hints = new HashMap<>();
            hints.put(EncodeHintType.MARGIN, 1);
            BitMatrix matriz = new QRCodeWriter()
                    .encode(texto, BarcodeFormat.QR_CODE, tamanho, tamanho, hints);

            int[] pixels = new int[tamanho * tamanho];
            for (int y = 0; y < tamanho; y++) {
                for (int x = 0; x < tamanho; x++) {
                    pixels[y * tamanho + x] = matriz.get(x, y) ? Color.BLACK : Color.WHITE;
                }
            }
            Bitmap bitmap = Bitmap.createBitmap(tamanho, tamanho, Bitmap.Config.ARGB_8888);
            bitmap.setPixels(pixels, 0, tamanho, 0, 0, tamanho, tamanho);
            return bitmap;
        } catch (WriterException e) {
            return null;
        }
    }

    private void compartilhar() {
        if (qr == null) return;
        try {
            File pasta = new File(getCacheDir(), "qr");
            if (!pasta.exists() && !pasta.mkdirs()) throw new IOException();
            File arquivo = new File(pasta, "qr_estabelecimento.png");
            try (FileOutputStream out = new FileOutputStream(arquivo)) {
                qr.compress(Bitmap.CompressFormat.PNG, 100, out);
            }
            Uri uri = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", arquivo);

            Intent intent = new Intent(Intent.ACTION_SEND);
            intent.setType("image/png");
            intent.putExtra(Intent.EXTRA_STREAM, uri);
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(intent, "Compartilhar QR Code"));
        } catch (IOException e) {
            Toast.makeText(this, "Não foi possível compartilhar o QR Code", Toast.LENGTH_SHORT).show();
        }
    }
}
