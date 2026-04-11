import tensorflow as tf
import os

# Disable AutoGraph for Python 3.13 compatibility
tf.config.run_functions_eagerly(True)

class StatelessForecastModel(tf.Module):
    @tf.function(input_signature=[
        tf.TensorSpec(shape=[1, 7], dtype=tf.float32), # x
        tf.TensorSpec(shape=[1, 7], dtype=tf.float32), # W_in (weights)
        tf.TensorSpec(shape=[1], dtype=tf.float32)     # b_in (bias)
    ], autograph=False)
    def infer(self, x, W_in, b_in):
        # We transpose W_in to [7, 1] for matmul
        result = tf.matmul(x, tf.transpose(W_in)) + b_in
        return {"result": result}

    @tf.function(input_signature=[
        tf.TensorSpec(shape=[1, 7], dtype=tf.float32), # x
        tf.TensorSpec(shape=[1, 1], dtype=tf.float32), # y (actual)
        tf.TensorSpec(shape=[1, 7], dtype=tf.float32), # W_in
        tf.TensorSpec(shape=[1], dtype=tf.float32)     # b_in
    ], autograph=False)
    def train(self, x, y, W_in, b_in):
        lr = 0.01
        with tf.GradientTape() as tape:
            tape.watch([W_in, b_in])
            # Pred = x * W^T + b
            prediction = tf.matmul(x, tf.transpose(W_in)) + b_in
            loss = tf.reduce_mean(tf.square(prediction - y))
        
        dW, db = tape.gradient(loss, [W_in, b_in])
        
        # New = old - lr * grad
        W_out = W_in - lr * dW
        b_out = b_in - lr * db
        
        return {
            "W_out": W_out,
            "b_out": b_out,
            "loss": tf.reshape(loss, [1, 1])
        }

# Create model
model = StatelessForecastModel()

# Export
signatures = {
    'infer': model.infer.get_concrete_function(),
    'train': model.train.get_concrete_function()
}

export_dir = "temp_saved_model"
tf.saved_model.save(model, export_dir, signatures=signatures)

# Convert to TFLite (Ultra-stable version)
converter = tf.lite.TFLiteConverter.from_saved_model(export_dir)
tflite_model = converter.convert()

# Save
model_path = "app/src/main/assets/base_forecast_model.tflite"
os.makedirs(os.path.dirname(model_path), exist_ok=True)
with open(model_path, "wb") as f:
    f.write(tflite_model)

print(f"✅ Success! Stateless AI (Final) saved to: {model_path}")
