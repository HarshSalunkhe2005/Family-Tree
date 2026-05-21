<template>
  <div
    :class="['family-node', genderClass, { highlighted: data.highlighted, 'pulse-glow': data.highlighted }]"
    :style="nodeStyle"
    @mouseenter="hovered = true"
    @mouseleave="hovered = false"
  >
    <Handle type="target" :position="Position.Top" id="top" class="invisible-handle" />

    <div class="node-body">
      <div class="avatar-ring">
        <q-icon :name="data.gender === 'female' ? 'woman' : 'man'" size="22px" />
      </div>
      <div class="node-text">
        <div class="node-name">{{ data.label }}</div>
        <div v-if="data.place" class="node-place">
          <q-icon name="place" size="10px" />
          <span>{{ data.place }}</span>
        </div>
      </div>
    </div>

    <!-- Highlight glow overlay -->
    <div v-if="data.highlighted" class="highlight-ring" />

    <!-- Collapse/Expand toggle -->
    <div
      v-if="data.hasChildren"
      class="collapse-toggle nodrag"
      @mousedown.stop
      @click.stop="data.onToggleCollapse?.()"
    >
      <q-icon :name="data.isCollapsed ? 'add' : 'remove'" size="16px" />
    </div>

    <Handle type="source" :position="Position.Bottom" id="bottom" class="invisible-handle" />
    <Handle type="source" :position="Position.Right" id="right" class="invisible-handle" />
    <Handle type="target" :position="Position.Left" id="left" class="invisible-handle" />
  </div>
</template>

<script setup>
import { ref, onMounted, computed } from 'vue';
import { Handle, Position } from '@vue-flow/core';
const props = defineProps(['data']);
const hovered = ref(false);
const mounted = ref(false);
const genderClass = props.data.gender === 'female' ? 'node-female' : 'node-male';

// Stagger animation based on optional animIndex from layout
const animDelay = (props.data.animIndex || 0) * 60;

const nodeStyle = computed(() => ({
  opacity: mounted.value ? 1 : 0,
  transform: mounted.value
    ? (hovered.value ? 'translateY(-3px) scale(1.02)' : 'scale(1)')
    : 'scale(0.3) translateY(20px)',
  transition: mounted.value
    ? 'all 0.25s cubic-bezier(0.4, 0, 0.2, 1)'
    : `opacity 0.5s cubic-bezier(0.34, 1.56, 0.64, 1) ${animDelay}ms, transform 0.55s cubic-bezier(0.34, 1.56, 0.64, 1) ${animDelay}ms`,
}));

onMounted(() => {
  requestAnimationFrame(() => {
    mounted.value = true;
  });
});
</script>

<style scoped>
.family-node {
  padding: 14px 18px;
  border-radius: 16px;
  min-width: 180px;
  max-width: 200px;
  cursor: pointer;
  backdrop-filter: blur(12px);
  position: relative;
  will-change: transform, opacity;
}

.node-body {
  display: flex;
  align-items: center;
  gap: 12px;
}

.avatar-ring {
  width: 40px;
  height: 40px;
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.node-text {
  overflow: hidden;
  display: flex;
  flex-direction: column;
  gap: 3px;
}

.node-name {
  font-weight: 700;
  font-size: 13px;
  letter-spacing: 0.8px;
  text-transform: uppercase;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.node-place {
  display: flex;
  align-items: center;
  gap: 3px;
  font-size: 11px;
  opacity: 0.55;
  white-space: nowrap;
}

.collapse-toggle {
  position: absolute;
  bottom: -14px;
  left: 50%;
  transform: translateX(-50%);
  width: 28px;
  height: 28px;
  background: #1e293b;
  border: 1.5px solid rgba(148, 163, 184, 0.4);
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  cursor: pointer;
  z-index: 50;
  transition: all 0.2s cubic-bezier(0.4, 0, 0.2, 1);
  box-shadow: 0 2px 8px rgba(0,0,0,0.4);
  color: #e2e8f0;
}

.collapse-toggle:hover {
  background: #334155;
  border-color: #a78bfa;
  color: #a78bfa;
  transform: translateX(-50%) scale(1.15);
}

/* Male theme */
.node-male {
  background: linear-gradient(145deg, rgba(15, 23, 42, 0.95), rgba(30, 41, 59, 0.9));
  border: 1.5px solid rgba(96, 165, 250, 0.5);
  box-shadow:
    0 0 0 1px rgba(96, 165, 250, 0.1),
    0 4px 24px rgba(96, 165, 250, 0.15),
    inset 0 1px 0 rgba(96, 165, 250, 0.08);
  color: #e0ecff;
}
.node-male .avatar-ring {
  background: rgba(59, 130, 246, 0.15);
  border: 1.5px solid rgba(96, 165, 250, 0.4);
  color: #60a5fa;
}

/* Female theme */
.node-female {
  background: linear-gradient(145deg, rgba(30, 10, 26, 0.95), rgba(50, 20, 40, 0.9));
  border: 1.5px solid rgba(244, 114, 182, 0.5);
  box-shadow:
    0 0 0 1px rgba(244, 114, 182, 0.1),
    0 4px 24px rgba(244, 114, 182, 0.15),
    inset 0 1px 0 rgba(244, 114, 182, 0.08);
  color: #ffe0ef;
}
.node-female .avatar-ring {
  background: rgba(236, 72, 153, 0.15);
  border: 1.5px solid rgba(244, 114, 182, 0.4);
  color: #f472b6;
}

/* ═══ Highlighted state (relation path) ═══ */
.highlighted.node-male {
  border-color: rgba(250, 204, 21, 0.8) !important;
  box-shadow:
    0 0 0 2px rgba(250, 204, 21, 0.3),
    0 0 30px rgba(250, 204, 21, 0.25),
    0 4px 24px rgba(96, 165, 250, 0.15) !important;
}
.highlighted.node-female {
  border-color: rgba(250, 204, 21, 0.8) !important;
  box-shadow:
    0 0 0 2px rgba(250, 204, 21, 0.3),
    0 0 30px rgba(250, 204, 21, 0.25),
    0 4px 24px rgba(244, 114, 182, 0.15) !important;
}

.highlighted .collapse-toggle {
  border-color: rgba(250, 204, 21, 0.8);
  color: #facc15;
}

/* Pulsing glow animation for highlighted nodes */
.pulse-glow {
  animation: pulseGlow 1.8s ease-in-out infinite;
}

@keyframes pulseGlow {
  0%, 100% {
    filter: brightness(1) drop-shadow(0 0 6px rgba(250, 204, 21, 0.3));
  }
  50% {
    filter: brightness(1.15) drop-shadow(0 0 18px rgba(250, 204, 21, 0.5));
  }
}

/* Gold highlight ring */
.highlight-ring {
  position: absolute;
  inset: -4px;
  border-radius: 20px;
  border: 2px solid rgba(250, 204, 21, 0.4);
  pointer-events: none;
  animation: ringPulse 2s ease-in-out infinite;
}

@keyframes ringPulse {
  0%, 100% { opacity: 0.4; transform: scale(1); }
  50% { opacity: 0.8; transform: scale(1.02); }
}

.invisible-handle {
  width: 8px !important;
  height: 8px !important;
  background: transparent !important;
  border: none !important;
  opacity: 0 !important;
  pointer-events: none !important;
}
</style>