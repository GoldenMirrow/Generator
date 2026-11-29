package com.miapp.ImagenGenerator;

import android.app.Activity;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.provider.MediaStore;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class MainActivity extends Activity {

    private EditText promptInput;
    private Spinner ratioSpinner;
    private Button btnGenerar, btnGuardar, themeToggle;
    private ImageView imgResultado;
    private LinearLayout layoutEstilos, backgroundContainer, placeholder;
    private TextView charCount, selectedStyle, imageInfo;
    private ProgressBar progressBar;
    private HorizontalScrollView backgroundScroll;
	private View overlayBackground;
	private RelativeLayout rootLayout;

    private Bitmap imagenGenerada;
    private String promptBaseEstilo = "";
    private String selectedStyleName = "Ninguno";
    private int selectedStyleIndex = -1;

    private Handler backgroundHandler = new Handler();
    private Runnable backgroundRunnable;
    private boolean isScrolling = true;
    private int scrollSpeed = 1;

    private String[] ratios = { "512x512", "768x768", "1024x1024", "768x1024", "1024x768" };
    private String[][] estilos = {
        {"Arte", "arte digital, "},
        {"Realista", "fotografía, realista, "},
        {"Anime", "anime, "},
        {"Pixel", "pixel art, "},
        {"Cyberpunk", "cyberpunk, "},
        {"Acuarela", "acuarela, "},
        {"Boceto", "boceto, "},
        {"Fantasía", "fantasía, "}
    };

    private SharedPreferences prefs;
    private int[] backgroundImages = {
        R.drawable.img1, R.drawable.img2, R.drawable.img3,
        R.drawable.img4, R.drawable.img5, R.drawable.img6
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        prefs = getSharedPreferences("app_prefs", MODE_PRIVATE);
        boolean oscuro = prefs.getBoolean("temaOscuro", true);
        setTheme(oscuro ? android.R.style.Theme_Black : android.R.style.Theme_Light);

        setContentView(R.layout.main);

		aplicarTemaFondo();
        inicializarVistas();
        configurarEstilos();
        configurarFondoAnimado();
        restaurarEstado(savedInstanceState);
    }

    private void inicializarVistas() {
        promptInput = (EditText) findViewById(R.id.promptInput);
        ratioSpinner = (Spinner) findViewById(R.id.ratioSpinner);
        btnGenerar = (Button) findViewById(R.id.btnGenerar);
        btnGuardar = (Button) findViewById(R.id.btnGuardar);
        imgResultado = (ImageView) findViewById(R.id.imgResultado);
        themeToggle = (Button) findViewById(R.id.themeToggle);
        layoutEstilos = (LinearLayout) findViewById(R.id.layoutEstilos);
        charCount = (TextView) findViewById(R.id.charCount);
        selectedStyle = (TextView) findViewById(R.id.selectedStyle);
        progressBar = (ProgressBar) findViewById(R.id.progressBar);
        backgroundScroll = (HorizontalScrollView) findViewById(R.id.animatedBackground);
        backgroundContainer = (LinearLayout) findViewById(R.id.backgroundContainer);
        placeholder = (LinearLayout) findViewById(R.id.placeholder);
        imageInfo = (TextView) findViewById(R.id.imageInfo);
		overlayBackground = findViewById(R.id.overlayBackground);
		rootLayout = (RelativeLayout) findViewById(R.id.rootLayout); 
		
		
        ArrayAdapter<String> adapter = new ArrayAdapter<String>(
            this, android.R.layout.simple_spinner_dropdown_item, ratios);
        ratioSpinner.setAdapter(adapter);
        ratioSpinner.setSelection(2);

        promptInput.addTextChangedListener(new TextWatcher() {
				@Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
				@Override public void onTextChanged(CharSequence s, int start, int before, int count) {
					int len = s.length();
					charCount.setText(len + "/150");
					charCount.setTextColor(len >= 150 ? Color.RED : Color.parseColor("#999999"));
				}
				@Override public void afterTextChanged(Editable s) {}
			});

        btnGenerar.setOnClickListener(new View.OnClickListener() {
				@Override
				public void onClick(View v) {
					if (!hayInternet()) {
						Toast.makeText(MainActivity.this, "Sin conexión a Internet", Toast.LENGTH_SHORT).show();
						return;
					}
					String promptUsuario = promptInput.getText().toString().trim();
					if (promptUsuario.length() == 0) {
						Toast.makeText(MainActivity.this, "Escribe algo primero", Toast.LENGTH_SHORT).show();
						return;
					}
					String ratio = ratioSpinner.getSelectedItem().toString();
					String promptCompleto = promptBaseEstilo + promptUsuario;
					generarImagen(promptCompleto, ratio);
				}
			});

        btnGuardar.setOnClickListener(new View.OnClickListener() {
				@Override
				public void onClick(View v) {
					if (imagenGenerada != null) guardarImagen(imagenGenerada);
				}
			});

        themeToggle.setOnClickListener(new View.OnClickListener() {
				@Override
				public void onClick(View v) {
					boolean actual = prefs.getBoolean("temaOscuro", true);
					prefs.edit().putBoolean("temaOscuro", !actual).apply();
					aplicarTemaFondo();
				}
			});
    }

    // --- Persistencia ---
    private void restaurarEstado(Bundle savedInstanceState) {
        if (savedInstanceState != null) {
            promptInput.setText(savedInstanceState.getString("prompt", ""));
            ratioSpinner.setSelection(savedInstanceState.getInt("ratioPos", 2));
            promptBaseEstilo = savedInstanceState.getString("estilo", "");
            selectedStyleName = savedInstanceState.getString("estiloNombre", "Ninguno");
            selectedStyleIndex = savedInstanceState.getInt("estiloIndex", -1);
        } else {
            promptBaseEstilo = prefs.getString("ultimoEstiloPrompt", "");
            selectedStyleName = prefs.getString("ultimoEstiloNombre", "Ninguno");
            selectedStyleIndex = prefs.getInt("ultimoEstiloIndex", -1);
        }

        if (!selectedStyleName.equals("Ninguno")) {
            selectedStyle.setText(selectedStyleName);
        }
        resaltarEstiloSeleccionado();

        File tmp = new File(getCacheDir(), "tmp_result.png");
        if (tmp.exists()) {
            Bitmap bmp = BitmapFactory.decodeFile(tmp.getAbsolutePath());
            if (bmp != null) {
                mostrarImagen(bmp, false);
            }
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putString("prompt", promptInput.getText().toString());
        out.putInt("ratioPos", ratioSpinner.getSelectedItemPosition());
        out.putString("estilo", promptBaseEstilo);
        out.putString("estiloNombre", selectedStyleName);
        out.putInt("estiloIndex", selectedStyleIndex);

        if (imagenGenerada != null && !imagenGenerada.isRecycled()) {
            FileOutputStream o = null;
            try {
                o = new FileOutputStream(new File(getCacheDir(), "tmp_result.png"));
                imagenGenerada.compress(Bitmap.CompressFormat.PNG, 100, o);
            } catch (IOException e) {
                Log.e("State", "Error guardando tmp: " + e.getMessage());
            } finally {
                if (o != null) {
                    try { o.close(); } catch (IOException ignored) {}
                }
            }
        }
    }

    // --- Estilos ---
    private void configurarEstilos() {
        layoutEstilos.removeAllViews();
        for (int i = 0; i < estilos.length; i++) {
            final int index = i;
            final Button button = new Button(this);
            button.setText(estilos[i][0]);
            button.setBackgroundResource(R.drawable.button_transparent);
            button.setTextColor(Color.parseColor("#CCCCCC"));
            button.setTextSize(11);

            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            params.setMargins(3, 3, 3, 3);
            button.setLayoutParams(params);
            button.setPadding(12, 6, 12, 6);

            button.setOnClickListener(new View.OnClickListener() {
					@Override
					public void onClick(View v) {
						promptBaseEstilo = estilos[index][1];
						selectedStyleName = estilos[index][0];
						selectedStyleIndex = index;
						selectedStyle.setText(selectedStyleName);

						prefs.edit()
							.putString("ultimoEstiloPrompt", promptBaseEstilo)
							.putString("ultimoEstiloNombre", selectedStyleName)
							.putInt("ultimoEstiloIndex", selectedStyleIndex)
							.apply();

						resaltarEstiloSeleccionado();
					}
				});
            layoutEstilos.addView(button);
        }
    }

    private void resaltarEstiloSeleccionado() {
        for (int i = 0; i < layoutEstilos.getChildCount(); i++) {
            View child = layoutEstilos.getChildAt(i);
            if (child instanceof Button) {
                if (i == selectedStyleIndex) {
                    child.setBackgroundColor(Color.parseColor("#40AAAAAA"));
                } else {
                    child.setBackgroundResource(R.drawable.button_transparent);
                }
            }
        }
    }

    // --- Fondo animado ---
    private void configurarFondoAnimado() {
        backgroundContainer.removeAllViews();
        for (int i = 0; i < 4; i++) {
            for (int imgRes : backgroundImages) {
                ImageView iv = new ImageView(this);
                iv.setLayoutParams(new LinearLayout.LayoutParams(
									   350, ViewGroup.LayoutParams.MATCH_PARENT));
                iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
                iv.setImageResource(imgRes);
                iv.setAlpha(0.15f);
                backgroundContainer.addView(iv);
            }
        }

        backgroundRunnable = new Runnable() {
            @Override
            public void run() {
                if (isScrolling && backgroundScroll != null) {
                    backgroundScroll.scrollBy(scrollSpeed, 0);
                    if (backgroundScroll.getScrollX() >=
                        backgroundContainer.getWidth() - backgroundScroll.getWidth()) {
                        backgroundScroll.scrollTo(0, 0);
                    }
                    backgroundHandler.postDelayed(this, 100);
                }
            }
        };
        backgroundHandler.post(backgroundRunnable);
    }

	private void aplicarTemaFondo() {
		boolean oscuro = prefs.getBoolean("temaOscuro", true);

		// Overlay: negro semitransparente ↔ blanco semitransparente
		if (overlayBackground != null) {
			overlayBackground.setBackgroundColor(oscuro ? 0x40000000 : 0x40FFFFFF);
		}

		// Icono del botón refleja el estado actual
		if (themeToggle != null) {
			themeToggle.setText(oscuro ? "🌙" : "☀️");
		}

		// BONUS: fondo base completo (si añadiste el ID al RelativeLayout)
		if (rootLayout != null) {
			rootLayout.setBackgroundColor(oscuro ? 0xFF0D0D0D : 0xFFF5F5F5);
		}
	}
	
    // --- Generación con reintentos ---
    private void generarImagen(final String prompt, final String ratio) {
        progressBar.setVisibility(View.VISIBLE);
        progressBar.setIndeterminate(false);
		progressBar.setProgress(0);
        btnGenerar.setEnabled(false);
        btnGenerar.setText("...");
        btnGuardar.setEnabled(false);

        new Thread(new Runnable() {
				@Override
				public void run() {
					final int MAX_REINTENTOS = 3;
					Bitmap resultado = null;
					String ultimoMensaje = "Error desconocido";

					for (int intento = 0; intento < MAX_REINTENTOS; intento++) {
						if (isActivityGone()) return;

						HttpURLConnection conn = null;
						InputStream is = null;
						try {
							String[] dim = ratio.split("x");
							int width = Integer.parseInt(dim[0]);
							int height = Integer.parseInt(dim[1]);

							String encodedPrompt = URLEncoder.encode(prompt, "UTF-8");
							String urlStr = "https://image.pollinations.ai/prompt/" + encodedPrompt
                                + "?width=" + width
                                + "&height=" + height
                                + "&seed=" + (int) (Math.random() * 999999)
                                + "&nologo=true"
                                + "&model=flux";

							Log.d("API", "Intento " + (intento + 1) + ": " + urlStr);

							URL url = new URL(urlStr);
							conn = (HttpURLConnection) url.openConnection();
							conn.setRequestMethod("GET");
							conn.setConnectTimeout(30000);
							conn.setReadTimeout(60000);
							conn.setRequestProperty("User-Agent", "ImagenGeneratorApp/1.0");

							int code = conn.getResponseCode();
							if (code == HttpURLConnection.HTTP_OK) {
								actualizarProgreso(25);
								is = conn.getInputStream();
								actualizarProgreso(50);
								Bitmap bmp = BitmapFactory.decodeStream(is);
								actualizarProgreso(75);
								if (bmp != null) {
									resultado = bmp;
									break;
								} else {
									throw new IOException("Bitmap nulo");
								}
							} else if (code == 429 || code >= 500) {
								ultimoMensaje = "Servidor ocupado (HTTP " + code + "). Reintentando...";
								Log.w("API", "HTTP " + code + ", reintentando");
							} else {
								ultimoMensaje = "Error HTTP " + code;
								Log.e("API", "Error no recuperable: " + code);
								break;
							}
						} catch (Exception e) {
							ultimoMensaje = e.getMessage() != null ? e.getMessage() : "Error de red";
							Log.e("API", "Fallo intento " + (intento + 1) + ": " + ultimoMensaje);
						} finally {
							if (is != null) {
								try { is.close(); } catch (IOException ignored) {}
							}
							if (conn != null) conn.disconnect();
						}

						if (intento < MAX_REINTENTOS - 1) {
							try {
								Thread.sleep((long) Math.pow(2, intento) * 2000);
							} catch (InterruptedException ie) {
								break;
							}
						}
					}

					final Bitmap finalBmp = resultado;
					final String finalMsg = ultimoMensaje;
					
					runOnUiThread(new Runnable() {
							@Override
							public void run() {
								if (isActivityGone()) return;

								if (finalBmp != null) {
									mostrarImagen(finalBmp, true);
									Toast.makeText(MainActivity.this, "✓ Imagen generada", Toast.LENGTH_SHORT).show();
								} else {
									Toast.makeText(MainActivity.this, "Error: " + finalMsg, Toast.LENGTH_LONG).show();
								}

								progressBar.setVisibility(View.GONE);
								btnGenerar.setEnabled(true);
								btnGenerar.setText("Generar");
								btnGuardar.setEnabled(true);
							}
						});
				}

				private void actualizarProgreso(final int progress){
					runOnUiThread(new Runnable(){
						@Override
						public void run(){
							progressBar.setProgress(progress);
						}
					});
				}
			}).start();
		}
				
    private void mostrarImagen(Bitmap bmp, boolean nueva) {
        if (imagenGenerada != null && !imagenGenerada.isRecycled()) {
            imgResultado.setImageDrawable(null);
            imagenGenerada.recycle();
        }
        imagenGenerada = bmp;
        imgResultado.setImageBitmap(imagenGenerada);
        imgResultado.setVisibility(View.VISIBLE);
        placeholder.setVisibility(View.GONE);
        btnGuardar.setVisibility(View.VISIBLE);

        String[] dim = ratioSpinner.getSelectedItem().toString().split("x");
        imageInfo.setText(dim[0] + "x" + dim[1] + " • " + selectedStyleName);
        imageInfo.setVisibility(View.VISIBLE);

        if (nueva) btnGuardar.setEnabled(true);
    }

    // --- Guardar (MediaStore en Q+, fallback antes) ---
    private void guardarImagen(Bitmap bitmap) {
        try {
            String timeStamp = new SimpleDateFormat("ddMM_HHmm", Locale.getDefault()).format(new Date());
            String fileName = "img_" + timeStamp + ".png";

            if (Build.VERSION.SDK_INT >= 29) {
                ContentValues values = new ContentValues();
                values.put(MediaStore.Images.Media.DISPLAY_NAME, fileName);
                values.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
                values.put(MediaStore.Images.Media.RELATIVE_PATH,
						   Environment.DIRECTORY_PICTURES + "/ImagenGenerator");

                Uri uri = getContentResolver().insert(
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
                if (uri != null) {
                    OutputStream os = null;
                    try {
                        os = getContentResolver().openOutputStream(uri);
                        bitmap.compress(Bitmap.CompressFormat.PNG, 95, os);
                    } finally {
                        if (os != null) try { os.close(); } catch (IOException ignored) {}
                    }
                }
            } else {
                File storageDir = Environment.getExternalStoragePublicDirectory(
                    Environment.DIRECTORY_PICTURES);
                File appDir = new File(storageDir, "ImagenGenerator");
                if (!appDir.exists()) appDir.mkdirs();
                File file = new File(appDir, fileName);

                FileOutputStream out = null;
                try {
                    out = new FileOutputStream(file);
                    bitmap.compress(Bitmap.CompressFormat.PNG, 95, out);
                    out.flush();
                } finally {
                    if (out != null) try { out.close(); } catch (IOException ignored) {}
                }

                Intent mediaScan = new Intent(Intent.ACTION_MEDIA_SCANNER_SCAN_FILE);
                mediaScan.setData(Uri.fromFile(file));
                sendBroadcast(mediaScan);
            }

            Toast.makeText(this, "Guardado en Galería ✓", Toast.LENGTH_SHORT).show();

        } catch (Exception e) {
            Log.e("Guardar", "Error: " + e.getMessage());
            Toast.makeText(this, "Error al guardar", Toast.LENGTH_SHORT).show();
        }
    }

    // --- Utilidades ---
    private boolean hayInternet() {
        ConnectivityManager cm = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
        if (cm == null) return false;
        NetworkInfo active = cm.getActiveNetworkInfo();
        return active != null && active.isConnected();
    }

    private boolean isActivityGone() {
        if (isFinishing()) return true;
        if (Build.VERSION.SDK_INT >= 17 && isDestroyed()) return true;
        return false;
    }

    // --- Ciclo de vida ---
    @Override
    protected void onPause() {
        super.onPause();
        isScrolling = false;
        if (backgroundHandler != null && backgroundRunnable != null) {
            backgroundHandler.removeCallbacks(backgroundRunnable);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        isScrolling = true;
        if (backgroundHandler != null && backgroundRunnable != null) {
            backgroundHandler.removeCallbacks(backgroundRunnable);
            backgroundHandler.post(backgroundRunnable);
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        isScrolling = false;
        if (backgroundHandler != null) {
            backgroundHandler.removeCallbacksAndMessages(null);
        }
        if (imagenGenerada != null && !imagenGenerada.isRecycled()) {
            imgResultado.setImageDrawable(null);
            imagenGenerada.recycle();
        }
    }
}
