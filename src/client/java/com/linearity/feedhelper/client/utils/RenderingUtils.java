package com.linearity.feedhelper.client.utils;

import com.linearity.feedhelper.client.utils.linedshapes.OutlineBalls;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.opengl.GL11;

import java.util.concurrent.ThreadLocalRandom;

import static com.linearity.feedhelper.client.utils.linedshapes.OutlineBalls.getSphereLinesCached;


public class RenderingUtils {

    public static final float[] ENDER_DRAGON_PURPLE = new float[]{
            0.7176471F + (ThreadLocalRandom.current().nextFloat() * ( 0.8745098F-0.7176471F)),
            0.F,
            0.8235294F + (ThreadLocalRandom.current().nextFloat() * ( 0.9764706F-0.8235294F)),
            0.5f};;

    public static int rectSize = 10;

    public static void renderBoxLines(AABB box, PoseStack matrices, VertexConsumer consumer, float[] color, Vec3 cameraPos) {
        Vector3f[] vertices = new Vector3f[] {
                new Vector3f((float)box.minX, (float)box.minY, (float)box.minZ),
                new Vector3f((float)box.maxX, (float)box.minY, (float)box.minZ),
                new Vector3f((float)box.maxX, (float)box.minY, (float)box.maxZ),
                new Vector3f((float)box.minX, (float)box.minY, (float)box.maxZ),
                new Vector3f((float)box.minX, (float)box.maxY, (float)box.minZ),
                new Vector3f((float)box.maxX, (float)box.maxY, (float)box.minZ),
                new Vector3f((float)box.maxX, (float)box.maxY, (float)box.maxZ),
                new Vector3f((float)box.minX, (float)box.maxY, (float)box.maxZ)
        };

        int[][] edges = new int[][]{
                {0,1},{1,2},{2,3},{3,0},
                {4,5},{5,6},{6,7},{7,4},
                {0,4},{1,5},{2,6},{3,7}
        };

        Matrix4f mat = matrices.last().pose();

        for (int[] edge : edges) {
            Vector3f from = vertices[edge[0]];
            Vector3f to = vertices[edge[1]];

            // 世界坐标减去摄像机位置
            Vec3 offsetFrom = new Vec3(from.x(), from.y(), from.z()).subtract(cameraPos);
            Vec3 offsetTo   = new Vec3(to.x(), to.y(), to.z()).subtract(cameraPos);

            putLine(consumer, mat, 0,0,0,
                    new Vector3f((float)offsetFrom.x, (float)offsetFrom.y, (float)offsetFrom.z),
                    new Vector3f((float)offsetTo.x,   (float)offsetTo.y,   (float)offsetTo.z),
                    color);
        }
    }


    public static Vec3 worldToScreen(Minecraft client, Vec3 worldPos) {
        Camera camera = client.gameRenderer.mainCamera();
        Vec3 camPos = camera.position(); // 摄像机位置
        Quaternionf rotation = camera.rotation(); // 摄像机旋转

        // 世界坐标相对摄像机
        Vec3 relative = worldPos.subtract(camPos);

        // 构造 view 矩阵：旋转 + 平移
        Vector4f vec = new Vector4f((float) relative.x, (float) relative.y, (float) relative.z, 1f);
        // 用四元数旋转（旋转相反方向）
        Quaternionf inverseRot = new Quaternionf(rotation).conjugate();
        Vector3f tmp = new Vector3f(vec.x(), vec.y(), vec.z());
        inverseRot.transform(tmp);
        vec.set(tmp.x(), tmp.y(), tmp.z(), 1f);

        // 构造投影矩阵
        float fov = client.options.fov().get().floatValue();
        float aspect = (float) client.getWindow().getGuiScaledWidth() / client.getWindow().getGuiScaledHeight();
        float near = 0.05f;
        float far = 1000f;
        float f = (float) (1.0 / Math.tan(Math.toRadians(fov / 2.0)));
        float[] proj = new float[16];
        proj[0] = f / aspect; proj[5] = f; proj[10] = (far + near) / (near - far); proj[11] = -1f;
        proj[14] = (2f * far * near) / (near - far);

        // Clip space
        float clipX = proj[0] * vec.x() + proj[2] * vec.z();
        float clipY = proj[5] * vec.y() + proj[6] * vec.z();
        float clipZ = proj[10] * vec.z() + proj[14];
        float clipW = -vec.z(); // 注意 Minecraft 使用右手系

        if (clipW == 0f) return null;

        float ndcX = clipX / clipW;
        float ndcY = clipY / clipW;
        float ndcZ = clipZ / clipW;

        // 裁剪
        if (ndcX < -1f || ndcX > 1f || ndcY < -1f || ndcY > 1f || ndcZ < -1f || ndcZ > 1f) {
            return null;
        }

        int sw = client.getWindow().getGuiScaledWidth();
        int sh = client.getWindow().getGuiScaledHeight();
        double screenX = (ndcX * 0.5 + 0.5) * sw;
        double screenY = (1.0 - (ndcY * 0.5 + 0.5)) * sh;

        return new Vec3(screenX, screenY, ndcZ);
    }

    public static void drawRect(GuiGraphicsExtractor context, int x1, int y1, int x2, int y2, int argb) {
        context.verticalLine(x1,y1,y2,argb);
        context.verticalLine(x2,y1,y2,argb);
        context.horizontalLine(x1,x2,y1,argb);
        context.horizontalLine(x1,x2,y2,argb);

    }

    public static void renderTransparentSphere(PoseStack matrices,
                                               SubmitNodeCollector collector,
                                               double x, double y, double z,
                                               float radius, float[] color,
                                               int latDivisions, int lonDivisions) {
// 获取线框层

        collector.submitCustomGeometry(
                matrices,
                RenderTypes.lines(),
                (pose, consumer) -> {
                    Matrix4f matrix = pose.pose();

                    // 设置线宽
                    GL11.glLineWidth(2.f);


                    for (OutlineBalls.Line line : getSphereLinesCached(radius,latDivisions,lonDivisions)) {

                        Vector3f a = line.a();
                        Vector3f b = line.b();

                        putLine(consumer,matrix,x,y,z,a,b,color);
                    }
                }
        );
    }

    // 画线段
    public static void putLine(VertexConsumer consumer, Matrix4f matrix,
                               double cx, double cy, double cz,
                               Vector3f from, Vector3f to, float[] color){
        putLine(consumer, matrix, cx, cy, cz, from, to, color,1);
    }
    public static void putLine(VertexConsumer consumer, Matrix4f matrix,
                                double cx, double cy, double cz,
                                Vector3f from, Vector3f to, float[] color, float lineWidth) {
        Vector3f normal = new Vector3f(to).sub(from).normalize(); // 简单法线

        // 起点
        consumer.addVertex(matrix, (float)(cx + from.x()), (float)(cy + from.y()), (float)(cz + from.z()))
                .setColor(color[0], color[1], color[2], color[3])
                .setUv(0f, 0f)      // UV0
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(0xF000F0)
                .setLineWidth(lineWidth)
                .setNormal(normal.x(), normal.y(), normal.z());

        // 终点
        consumer.addVertex(matrix, (float)(cx + to.x()), (float)(cy + to.y()), (float)(cz + to.z()))
                .setColor(color[0], color[1], color[2], color[3])
                .setUv(0f, 0f)      // UV0
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(0xF000F0)
                .setLineWidth(lineWidth)
                .setNormal(normal.x(), normal.y(), normal.z());
    }

    private static Vector3f sphericalToCartesian(float radius, float lat, float lon) {
        float x = (float)(radius * Math.sin(lat) * Math.cos(lon));
        float y = (float)(radius * Math.cos(lat));
        float z = (float)(radius * Math.sin(lat) * Math.sin(lon));
        return new Vector3f(x, y, z);
    }

    private static final RenderType BEACON_BEAM = RenderTypes.beaconBeam(
            Identifier.fromNamespaceAndPath("minecraft", "textures/entity/beacon_beam.png"),true);
    public static void renderBeam(PoseStack matrices, SubmitNodeCollector submitNodeCollector, Vec3 start, Vec3 end, float[] color, float width) {
        Minecraft client = Minecraft.getInstance();
        submitNodeCollector.submitCustomGeometry(matrices,
                BEACON_BEAM,
                (pose, consumer) -> {

                    Vec3 dir = end.subtract(start).normalize();
                    var camera = client.getEntityRenderDispatcher().camera;
                    if (camera == null){
                        return;
                    }
                    float yaw = camera.yRot();
                    float pitch = camera.xRot();

// 转成弧度
                    double yawRad = Math.toRadians(-yaw);
                    double pitchRad = Math.toRadians(-pitch);

// 摄像机朝向向量
                    Vec3 cameraDir = new Vec3(
                            Math.sin(yawRad) * Math.cos(pitchRad),
                            Math.sin(pitchRad),
                            Math.cos(yawRad) * Math.cos(pitchRad)
                    ).normalize();

                    // 摄像机右向量
                    Vec3 right = dir.cross(cameraDir).normalize().scale(width / 2.0);
                    if (right.lengthSqr() < 1e-6) right = new Vec3(width / 2.0, 0, 0);

                    Vec3 up = right.cross(dir).normalize().scale(width / 2.0);

                    Matrix4f matrix = matrices.last().pose();

                    // 八个角点组成柱体
                    Vec3[] corners = new Vec3[]{
                            start.add(right).add(up),
                            start.add(right).subtract(up),
                            start.subtract(right).subtract(up),
                            start.subtract(right).add(up),
                            end.add(right).add(up),
                            end.add(right).subtract(up),
                            end.subtract(right).subtract(up),
                            end.subtract(right).add(up)
                    };

                    // 六个面，每面四个顶点
                    int[][] faces = new int[][]{
                            {0,1,5,4}, // 右面
                            {1,2,6,5}, // 后面
                            {2,3,7,6}, // 左面
                            {3,0,4,7}, // 前面
                            {0,3,2,1}, // 底面
                            {4,5,6,7}  // 顶面
                    };

                    for (int[] face : faces) {
                        consumer.addVertex(matrix, (float) corners[face[0]].x, (float) corners[face[0]].y, (float) corners[face[0]].z)
                                .setColor(color[0], color[1], color[2], color[3])
                                .setUv(0f, 0f)
                                .setOverlay(OverlayTexture.NO_OVERLAY)
                                .setLight(0xF000F0)
                                .setNormal(0f,1f,0f);

                        consumer.addVertex(matrix, (float) corners[face[1]].x, (float) corners[face[1]].y, (float) corners[face[1]].z)
                                .setColor(color[0], color[1], color[2], color[3])
                                .setUv(1f, 0f)
                                .setOverlay(OverlayTexture.NO_OVERLAY)
                                .setLight(0xF000F0)
                                .setNormal(0f,1f,0f);

                        consumer.addVertex(matrix, (float) corners[face[2]].x, (float) corners[face[2]].y, (float) corners[face[2]].z)
                                .setColor(color[0], color[1], color[2], color[3])
                                .setUv(1f, 1f)
                                .setOverlay(OverlayTexture.NO_OVERLAY)
                                .setLight(0xF000F0)
                                .setNormal(0f,1f,0f);

                        consumer.addVertex(matrix, (float) corners[face[3]].x, (float) corners[face[3]].y, (float) corners[face[3]].z)
                                .setColor(color[0], color[1], color[2], color[3])
                                .setUv(0f, 1f)
                                .setOverlay(OverlayTexture.NO_OVERLAY)
                                .setLight(0xF000F0)
                                .setNormal(0f,1f,0f);
                    }
                }
        );
    }

}
